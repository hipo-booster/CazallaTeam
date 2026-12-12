package workshop.recommendation;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RecommendationController {
    private final RecommendationService service;

    RecommendationController(RecommendationService service) {
        this.service = service;
    }

    @PostMapping("/api/recommendations")
    public Response recommend(@Valid @RequestBody Request request) {
        return new Response(service.recommend(request));
    }

    public enum Context { PRODUCT_DETAIL, CART }
    public record Item(@NotNull @Positive Long productId, @NotNull @Positive Integer quantity) {}
    public record Purchase(@NotEmpty List<@NotNull @Valid Item> items) {}
    public record Request(
            @NotNull Context context,
            @Positive Long productId,
            @NotNull List<@NotNull @Valid Item> cartItems,
            @NotNull List<@NotNull @Valid Purchase> purchaseHistory) {
        @JsonIgnore
        @AssertTrue(message = "productId is required for PRODUCT_DETAIL and not allowed for CART")
        public boolean isProductContextValid() {
            return context == null || ((context == Context.PRODUCT_DETAIL) == (productId != null));
        }
    }
    public record Response(List<Long> productIds) {}
}
