package com.cazalla.recommendation_service;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record RecommendationRequest(
        @NotNull Context context,
        @Positive Long productId,
        @NotNull List<@NotNull @Valid Item> cartItems,
        @NotNull List<@NotNull @Valid Purchase> purchaseHistory) {

    public enum Context { PRODUCT_DETAIL, CART }

    public record Item(@NotNull @Positive Long productId, @NotNull @Positive Long quantity) {}

    public record Purchase(@NotEmpty List<@NotNull @Valid Item> items) {}

    /**
     * Valida que el identificador de producto esté presente solo en el contexto
     * {@link Context#PRODUCT_DETAIL}.
     *
     * @return {@code true} si la combinación de contexto e identificador es válida
     */
    @JsonIgnore
    @AssertTrue(message = "productId is required for PRODUCT_DETAIL and must be absent for CART")
    public boolean isProductContextValid() {
        return context == null || (context == Context.PRODUCT_DETAIL ? productId != null : productId == null);
    }
}
