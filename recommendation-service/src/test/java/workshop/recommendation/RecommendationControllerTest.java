package workshop.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.MockServerRestTemplateCustomizer;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "recommendations.commerce-url=http://commerce.test",
        "recommendations.openai.api-key=test-key",
        "recommendations.openai.model=gpt-4o-mini"
})
@AutoConfigureMockMvc
class RecommendationControllerTest {
    private static final String CART = "{\"context\":\"CART\",\"cartItems\":[],\"purchaseHistory\":[]}";
    private static final String CATALOG_URL = "http://commerce.test/api/products";
    private static final String OPENAI_URL = "https://api.openai.com/v1/chat/completions";
    private static final String CATALOG = """
            [{"id":2,"name":"Cable"},{"id":3},{"id":4},{"id":5},{"id":6},{"id":7}]
            """;

    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @Autowired MockServerRestTemplateCustomizer mockHttp;

    @TestConfiguration
    static class HttpTestConfig {
        @Bean
        MockServerRestTemplateCustomizer mockHttp() {
            return new MockServerRestTemplateCustomizer();
        }
    }

    private MockRestServiceServer upstreams() {
        return mockHttp.getServer();
    }

    @AfterEach
    void resetUpstreams() {
        try {
            upstreams().verify();
        } finally {
            upstreams().reset();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"context\":\"PRODUCT_DETAIL\",\"productId\":1,\"cartItems\":[],\"purchaseHistory\":[]}",
        "{\"context\":\"CART\",\"cartItems\":[{\"productId\":2,\"quantity\":1}],\"purchaseHistory\":[{\"items\":[{\"productId\":3,\"quantity\":2}]}]}"
    })
    void ranksCatalogIdsForBothContextsAndKeepsOnlyFiveDistinctMatches(String body) throws Exception {
        upstreams().expect(requestTo(CATALOG_URL)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(CATALOG, MediaType.APPLICATION_JSON));
        upstreams().expect(requestTo(OPENAI_URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(request -> {
                    var payload = json.readTree(((MockClientHttpRequest) request).getBodyAsString());
                    var input = json.readTree(payload.at("/messages/1/content").asText());
                    assertThat(json.treeToValue(input.path("request"), RecommendationController.Request.class))
                            .isEqualTo(json.readValue(body, RecommendationController.Request.class));
                    assertThat(input.at("/catalog/0/name").asText()).isEqualTo("Cable");
                    assertThat(payload.at("/response_format/type").asText()).isEqualTo("json_schema");
                })
                .andRespond(withSuccess(openAiAnswer("{\"productIds\":[999,7,7,6,3,4,2,5]}"),
                        MediaType.APPLICATION_JSON));
        api.perform(post("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(content().json("{\"productIds\":[7,6,3,4,2]}", true));
    }

    @Test
    void returnsNoRecommendationsForAnEmptyCatalogWithoutCallingOpenAi() throws Exception {
        upstreams().expect(requestTo(CATALOG_URL)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        api.perform(post("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content(CART))
                .andExpect(status().isOk()).andExpect(content().json("{\"productIds\":[]}", true));
    }

    @Test
    void reportsOpenAiFailureInsteadOfReturningAnEmptyRanking() throws Exception {
        upstreams().expect(requestTo(CATALOG_URL)).andRespond(withSuccess(CATALOG, MediaType.APPLICATION_JSON));
        upstreams().expect(requestTo(OPENAI_URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        api.perform(post("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content(CART))
                .andExpect(status().isBadGateway());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{\"productIds\":[2.5]}", "{\"productIds\":[]}{}"})
    void rejectsInvalidModelOutput(String body) throws Exception {
        upstreams().expect(requestTo(CATALOG_URL)).andRespond(withSuccess(CATALOG, MediaType.APPLICATION_JSON));
        upstreams().expect(requestTo(OPENAI_URL))
                .andRespond(withSuccess(openAiAnswer(body), MediaType.APPLICATION_JSON));
        api.perform(post("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content(CART))
                .andExpect(status().isBadGateway());
    }

    @Test
    void reportsMissingApiKeyWithoutCallingUpstreams() {
        var unusedUpstreams = new MockServerRestTemplateCustomizer();
        var service = new RecommendationService(new RestTemplateBuilder(unusedUpstreams), json,
                "http://commerce.test", "", "gpt-4o-mini");
        var request = new RecommendationController.Request(RecommendationController.Context.CART,
                null, List.of(), List.of());
        assertThatThrownBy(() -> service.recommend(request))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        unusedUpstreams.getServer().verify();
    }

    private String openAiAnswer(String body) throws Exception {
        return json.writeValueAsString(Map.of("choices", List.of(
                Map.of("finish_reason", "stop", "message", Map.of("content", body)))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"context\":\"PRODUCT_DETAIL\",\"cartItems\":[],\"purchaseHistory\":[]}",
        "{\"context\":\"CART\",\"productId\":1,\"cartItems\":[],\"purchaseHistory\":[]}",
        "{\"context\":\"CART\",\"cartItems\":[],\"purchaseHistory\":[{\"items\":[{\"productId\":3,\"quantity\":0}]}]}",
        "{\"context\":\"CART\",\"cartItems\":[{\"productId\":2,\"quantity\":1.5}],\"purchaseHistory\":[]}",
        "{\"context\":\"CART\",\"cartItems\":[null],\"purchaseHistory\":[]}",
        "{\"context\":\"CART\",\"cartItems\":[]}"
    })
    void rejectsMalformedContextAndHistory(String body) throws Exception {
        api.perform(post("/api/recommendations").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }
}
