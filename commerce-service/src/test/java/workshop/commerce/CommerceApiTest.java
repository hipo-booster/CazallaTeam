package workshop.commerce;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:commerce-api")
@AutoConfigureMockMvc
class CommerceApiTest {
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;

    @Test
    void servesEightSeededCategoriesWithThreeToFiveProductsEach() throws Exception {
        var categories = api.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andReturn();
        for (var category : json.readTree(categories.getResponse().getContentAsString())) {
            api.perform(get("/api/products").param("categoryId", category.get("id").asText()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(allOf(greaterThanOrEqualTo(3), lessThanOrEqualTo(5))));
        }
    }

    @Test
    void managesCatalogAndProtectsCategoryWithProducts() throws Exception {
        var category = api.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Prueba\",\"description\":\"Descripción\"}"))
                .andExpect(status().isCreated()).andReturn();
        long categoryId = json.readTree(category.getResponse().getContentAsString()).get("id").asLong();
        api.perform(get("/api/categories/{id}", categoryId)).andExpect(jsonPath("$.name").value("Prueba"));
        api.perform(put("/api/categories/{id}", categoryId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Prueba editada\",\"description\":\"Descripción\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Prueba editada"));
        api.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(product(99999, "8.75")))
                .andExpect(status().isBadRequest());
        var created = api.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content(product(categoryId, "8.75")))
                .andExpect(status().isCreated()).andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        api.perform(get("/api/products/{id}", id)).andExpect(jsonPath("$.price").value(8.75));
        api.perform(put("/api/products/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(product(categoryId, "9.50")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.price").value(9.5));
        api.perform(get("/api/products").param("categoryId", String.valueOf(categoryId)))
                .andExpect(jsonPath("$.length()").value(1));
        api.perform(delete("/api/categories/{id}", categoryId)).andExpect(status().isConflict());
        api.perform(delete("/api/products/{id}", id)).andExpect(status().isNoContent());
        api.perform(delete("/api/categories/{id}", categoryId)).andExpect(status().isNoContent());
        api.perform(get("/api/categories/{id}", categoryId)).andExpect(status().isNotFound());
    }

    @Test
    void calculatesTotalsAndKeepsOrderSnapshotAfterCatalogChanges() throws Exception {
        var product = api.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(product(1, "8.75")))
                .andExpect(status().isCreated()).andReturn();
        long productId = json.readTree(product.getResponse().getContentAsString()).get("id").asLong();
        var order = api.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"total\":0.01,\"items\":[{\"productId\":%d,\"quantity\":3}]}".formatted(productId)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(26.25))
                .andExpect(jsonPath("$.status").value("CONFIRMED")).andReturn();
        long orderId = json.readTree(order.getResponse().getContentAsString()).get("id").asLong();
        api.perform(delete("/api/products/{id}", productId)).andExpect(status().isNoContent());
        api.perform(get("/api/orders")).andExpect(jsonPath("$[0].items[0].unitPrice").value(8.75))
                .andExpect(jsonPath("$[0].items[0].name").value("Pieza de prueba"));
        api.perform(patch("/api/orders/{id}/status", orderId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    void rejectsNonpositiveQuantitiesAndDuplicateItems() throws Exception {
        api.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":1,\"quantity\":0}]}"))
                .andExpect(status().isBadRequest());
        api.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":1,\"quantity\":1},{\"productId\":1,\"quantity\":2}]}"))
                .andExpect(status().isBadRequest());
    }

    private String product(long categoryId, String price) {
        return """
                {"categoryId":%d,"price":%s,"name":"Pieza de prueba","description":"Descripción","icon":"cup","color":"#EEEEEE"}
                """.formatted(categoryId, price);
    }
}
