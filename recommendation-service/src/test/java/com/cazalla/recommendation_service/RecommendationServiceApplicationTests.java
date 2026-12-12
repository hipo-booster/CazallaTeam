package com.cazalla.recommendation_service;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RecommendationServiceApplicationTests {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpServer UPSTREAM = startUpstream();
    private static final AtomicInteger CATALOG_CALLS = new AtomicInteger();
    private static final AtomicInteger MODEL_CALLS = new AtomicInteger();
    private static final String DETAIL = """
            {"context":"PRODUCT_DETAIL","productId":1,"cartItems":[{"productId":2,"quantity":1}],
             "purchaseHistory":[{"items":[{"productId":3,"quantity":2}]}]}
            """;
    private static volatile int catalogStatus;
    private static volatile int providerStatus;
    private static volatile String catalogBody;
    private static volatile String providerBody;
    private static volatile String capturedPayload;
    private static volatile String capturedAuthorization;

    @Value("${local.server.port}")
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();

    /**
     * Configura las direcciones del servidor upstream usado por los tests.
     *
     * @param properties registro dinámico de propiedades de Spring
     */
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        String base = "http://127.0.0.1:" + UPSTREAM.getAddress().getPort();
        properties.add("recommendation.commerce-base-url", () -> base);
        properties.add("recommendation.llm-base-url", () -> base + "/v1/");
        properties.add("recommendation.llm-model", () -> "test-model");
        properties.add("recommendation.llm-api-key", () -> "test-key");
    }

    /**
     * Restablece estados, respuestas y contadores antes de cada prueba.
     */
    @BeforeEach
    void resetUpstreams() {
        catalogStatus = 200;
        providerStatus = 200;
        catalogBody = JSON.writeValueAsString(IntStream.rangeClosed(1, 8).mapToObj(id -> Map.of(
                "id", id, "categoryId", 1, "name", "Product " + id, "description", "Description " + id,
                "price", 10.50, "icon", "box", "color", "#112233")).toList());
        providerBody = completion("{\"productIds\":[4,5]}");
        capturedPayload = null;
        capturedAuthorization = null;
        CATALOG_CALLS.set(0);
        MODEL_CALLS.set(0);
    }

    /**
     * Detiene el servidor HTTP auxiliar al finalizar la clase de pruebas.
     */
    @AfterAll
    static void stopUpstream() {
        UPSTREAM.stop(0);
    }

    /**
     * Comprueba el contexto de detalle con listas vacías y el reenvío completo del catálogo.
     *
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @Test
    void acceptsProductDetailWithEmptyListsAndForwardsCatalogAndContext() throws Exception {
        String request = """
                {"context":"PRODUCT_DETAIL","productId":1,"cartItems":[],"purchaseHistory":[],"extra":"allowed"}
                """;
        assertSuccess(post(request), List.of(4, 5));
        JsonNode payload = JSON.readTree(capturedPayload);
        assertThat(payload.path("model").asString()).isEqualTo("test-model");
        assertThat(payload.at("/response_format/type").asString()).isEqualTo("json_object");
        assertThat(capturedAuthorization).isEqualTo("Bearer test-key");
        JsonNode data = JSON.readTree(payload.at("/messages/1/content").asString());
        assertThat(data.path("catalog").size()).isEqualTo(8);
        assertThat(data.at("/catalog/0/name").asString()).isEqualTo("Product 1");
        assertThat(data.at("/catalog/0/categoryId").intValue()).isEqualTo(1);
        assertThat(data.at("/catalog/0/description").asString()).isEqualTo("Description 1");
        assertThat(data.at("/catalog/0/price").doubleValue()).isEqualTo(10.50);
        assertThat(data.at("/context/productId").intValue()).isEqualTo(1);
        assertThat(data.at("/context/cartItems").isArray()).isTrue();
        assertThat(data.at("/context/purchaseHistory").isArray()).isTrue();
        assertThat(data.path("context").has("extra")).isFalse();
        assertThat(CATALOG_CALLS).hasValue(1);
        assertThat(MODEL_CALLS).hasValue(1);
    }

    /**
     * Comprueba el contexto de carrito sin excluir productos actuales o previamente comprados.
     *
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @Test
    void acceptsCartAndForwardsHistoryWithoutExcludingPurchasedOrCurrentProducts() throws Exception {
        String request = """
                {"context":"CART","cartItems":[{"productId":2,"quantity":1}],
                 "purchaseHistory":[{"items":[{"productId":3,"quantity":2}]}]}
                """;
        providerBody = completion("{\"productIds\":[2,3,1]}");
        assertSuccess(post(request), List.of(2, 3, 1));
        JsonNode context = JSON.readTree(JSON.readTree(capturedPayload).at("/messages/1/content").asString())
                .path("context");
        assertThat(context.path("context").asString()).isEqualTo("CART");
        assertThat(context.at("/cartItems/0/productId").intValue()).isEqualTo(2);
        assertThat(context.at("/purchaseHistory/0/items/0/quantity").intValue()).isEqualTo(2);

        providerBody = completion("{\"productIds\":[1,2,3]}");
        assertSuccess(post(DETAIL), List.of(1, 2, 3));
    }

    /**
     * Comprueba que se acepten carrito e historial vacíos.
     *
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @Test
    void acceptsEmptyCartAndHistory() throws Exception {
        assertSuccess(post("{\"context\":\"CART\",\"cartItems\":[],\"purchaseHistory\":[]}"), List.of(4, 5));
    }

    /**
     * Comprueba que se filtre el resultado antes del límite y se conserve el orden.
     *
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @Test
    void filtersBeforeLimitingAndPreservesOrder() throws Exception {
        providerBody = completion("{\"productIds\":[999,8,8,999,7,7,6,5,4,3,2,1]}");
        assertSuccess(post(DETAIL), List.of(8, 7, 6, 5, 4));
    }

    /**
     * Comprueba que el modelo pueda devolver una lista vacía o solo identificadores inexistentes.
     *
     * @param content cuerpo JSON de la respuesta simulada del modelo
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest
    @ValueSource(strings = {"{\"productIds\":[]}", "{\"productIds\":[999,0,-1]}"})
    void returnsValidEmptyResults(String content) throws Exception {
        providerBody = completion(content);
        assertSuccess(post(DETAIL), List.of());
    }

    /**
     * Comprueba que un catálogo vacío siga enviando contexto al modelo.
     *
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @Test
    void emptyCatalogStillProvidesContextToModelAndFiltersProposals() throws Exception {
        catalogBody = "[]";
        assertSuccess(post(DETAIL), List.of());
        assertThat(MODEL_CALLS).hasValue(1);
    }

    /**
     * Comprueba que los campos inválidos sean rechazados antes de llamar a upstream.
     *
     * @param path ruta JSON del campo que se modifica
     * @param replacement valor de reemplazo, o {@code null} para eliminar el campo
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest(name = "invalid {0} = {1}")
    @MethodSource("invalidFields")
    void rejectsInvalidFieldsBeforeCallingUpstreams(String path, String replacement) throws Exception {
        ObjectNode input = (ObjectNode) JSON.readTree(DETAIL);
        int separator = path.lastIndexOf('/');
        ObjectNode parent = (ObjectNode) input.at(path.substring(0, separator));
        String field = path.substring(separator + 1);
        if (replacement == null) {
            parent.remove(field);
        } else {
            parent.set(field, JSON.readTree(replacement));
        }
        HttpResponse<String> response = post(JSON.writeValueAsString(input));
        assertError(response, 400, "INVALID_REQUEST");
        assertThat(CATALOG_CALLS).hasValue(0);
        assertThat(MODEL_CALLS).hasValue(0);
    }

    /**
     * Genera casos parametrizados con campos JSON inválidos.
     *
     * @return combinaciones de rutas y valores que deben ser rechazados
     */
    static Stream<Arguments> invalidFields() {
        Stream<Arguments> numbers = Stream.of("/productId", "/cartItems/0/productId", "/cartItems/0/quantity",
                        "/purchaseHistory/0/items/0/productId", "/purchaseHistory/0/items/0/quantity")
                .flatMap(path -> Stream.of("0", "-1", "1.5", "1.0", "\"1\"", "true", "null", "[]", "{}", "9223372036854775808")
                        .map(value -> Arguments.of(path, value)));
        Stream<Arguments> lists = Stream.of("/cartItems", "/purchaseHistory", "/purchaseHistory/0/items")
                .flatMap(path -> Stream.of(null, "null", "{}", "\"\"", "1", "[null]")
                        .map(value -> Arguments.of(path, value)));
        return Stream.concat(Stream.concat(numbers, lists), Stream.of(
                Arguments.of("/context", null), Arguments.of("/context", "null"),
                Arguments.of("/context", "\"OTHER\""), Arguments.of("/context", "0"),
                Arguments.of("/context", "\"0\""), Arguments.of("/context", "\"CART\""),
                Arguments.of("/productId", null), Arguments.of("/cartItems/0/productId", null),
                Arguments.of("/cartItems/0/quantity", null),
                Arguments.of("/purchaseHistory/0/items/0/productId", null),
                Arguments.of("/purchaseHistory/0/items/0/quantity", null),
                Arguments.of("/purchaseHistory/0/items", "[]")));
    }

    /**
     * Comprueba que el cuerpo raíz sea un objeto JSON válido.
     *
     * @param body cuerpo enviado al endpoint
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "{", "{} {}", ""})
    void rejectsInvalidRootJson(String body) throws Exception {
        assertError(post(body), 400, "INVALID_REQUEST");
        assertThat(CATALOG_CALLS).hasValue(0);
    }

    /**
     * Comprueba que los fallos del proveedor no revelen su cuerpo ni credenciales.
     *
     * @param status estado HTTP devuelto por el proveedor
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest
    @ValueSource(ints = {401, 429, 500})
    void exposesProviderFailuresWithoutLeakingProviderBody(int status) throws Exception {
        providerStatus = status;
        providerBody = "private upstream details";
        HttpResponse<String> response = post(DETAIL);
        assertError(response, 502, "PROVIDER_ERROR");
        assertThat(response.body()).doesNotContain(providerBody, "test-key");
    }

    /**
     * Comprueba que un fallo de catálogo impida la llamada al modelo.
     *
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @Test
    void exposesCatalogHttpFailureWithoutCallingModel() throws Exception {
        catalogStatus = 503;
        assertError(post(DETAIL), 502, "CATALOG_ERROR");
        assertThat(MODEL_CALLS).hasValue(0);
    }

    /**
     * Comprueba el rechazo de respuestas de catálogo mal formadas o incompletas.
     *
     * @param body cuerpo devuelto por el catálogo simulada
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest
    @ValueSource(strings = {"not JSON", "null", "{}", "[null]", "[{\"name\":\"Missing id\"}]",
            "[{\"id\":0}]", "[{\"id\":\"1\"}]", "[{\"id\":1.5}]", ""})
    void exposesMalformedCatalogWithoutCallingModel(String body) throws Exception {
        catalogBody = body;
        assertError(post(DETAIL), 502, "CATALOG_ERROR");
        assertThat(MODEL_CALLS).hasValue(0);
    }

    /**
     * Comprueba que el contenido inválido del modelo produzca un error explícito.
     *
     * @param content contenido devuelto dentro de la respuesta del modelo
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest
    @ValueSource(strings = {"not JSON", "null", "[]", "{}", "{\"productIds\":null}",
            "{\"productIds\":[1.5]}", "{\"productIds\":[\"1\"]}", "{\"productIds\":[true]}",
            "{\"productIds\":[null]}", "{\"productIds\":[9223372036854775808]}",
            "{\"productIds\":[]} {}", "```json\n{\"productIds\":[]}\n```", ""})
    void exposesInvalidModelContentRatherThanReturningEmptySuccess(String content) throws Exception {
        providerBody = completion(content);
        assertError(post(DETAIL), 502, "INVALID_MODEL_RESPONSE");
    }

    /**
     * Comprueba que envelopes incompletos o finales no válidos del proveedor sean rechazados.
     *
     * @param body respuesta completa simulada del proveedor
     * @throws Exception si falla la solicitud o la validación HTTP
     */
    @ParameterizedTest
    @ValueSource(strings = {"not JSON", "null", "{}", "{\"choices\":[]}",
            "{\"choices\":[{\"finish_reason\":\"length\",\"message\":{\"content\":\"{\\\"productIds\\\":[]}\"}}]}",
            "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":null,\"refusal\":\"No\"}}]}", ""})
    void exposesInvalidOrIncompleteProviderEnvelope(String body) throws Exception {
        providerBody = body;
        assertError(post(DETAIL), 502, "INVALID_MODEL_RESPONSE");
    }

    /**
     * Envía una solicitud POST al endpoint de recomendaciones.
     *
     * @param body contenido JSON de la solicitud
     * @return respuesta HTTP recibida
     * @throws IOException si ocurre un error de entrada/salida
     * @throws InterruptedException si se interrumpe la solicitud
     */
    private HttpResponse<String> post(String body) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/recommendations"))
                        .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Comprueba una respuesta correcta y su lista de identificadores.
     *
     * @param response respuesta HTTP obtenida
     * @param ids identificadores esperados
     */
    private static void assertSuccess(HttpResponse<String> response, List<Integer> ids) {
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body())).isEqualTo(JSON.valueToTree(Map.of("productIds", ids)));
    }

    /**
     * Comprueba el estado HTTP y el código de error de una respuesta.
     *
     * @param response respuesta HTTP obtenida
     * @param status estado HTTP esperado
     * @param code código de error esperado en el cuerpo
     */
    private static void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(JSON.readTree(response.body()).path("code").asString()).isEqualTo(code);
        assertThat(JSON.readTree(response.body()).path("message").asString()).isNotBlank();
    }

    /**
     * Construye una respuesta compatible con el envelope usado por el proveedor de modelo.
     *
     * @param content texto JSON que se devolverá como contenido del mensaje
     * @return respuesta completa serializada
     */
    private static String completion(String content) {
        return JSON.writeValueAsString(Map.of("choices", List.of(Map.of(
                "finish_reason", "stop", "message", Map.of("content", content)))));
    }

    /**
     * Inicia el servidor HTTP local que simula catálogo y proveedor de modelo.
     *
     * @return servidor local iniciado
     * @throws ExceptionInInitializerError si no puede crear o abrir el servidor
     */
    private static HttpServer startUpstream() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/products", exchange -> {
                CATALOG_CALLS.incrementAndGet();
                respond(exchange, catalogStatus, catalogBody);
            });
            server.createContext("/v1/chat/completions", exchange -> {
                MODEL_CALLS.incrementAndGet();
                capturedAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
                capturedPayload = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                respond(exchange, providerStatus, providerBody);
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /**
     * Escribe una respuesta JSON en una solicitud HTTP simulada.
     *
     * @param exchange intercambio HTTP recibido
     * @param status estado HTTP que se debe devolver
     * @param body cuerpo JSON de la respuesta
     * @throws IOException si no puede escribir o cerrar la respuesta
     */
    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
        exchange.close();
    }
}
