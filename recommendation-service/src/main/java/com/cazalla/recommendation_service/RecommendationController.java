package com.cazalla.recommendation_service;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RecommendationController {
    record Response(List<Long> productIds) {}

    private final RecommendationGateway gateway;

    /**
     * Crea el controlador con la puerta de enlace usada para obtener datos y propuestas.
     *
     * @param gateway servicio que consulta el catálogo y el modelo
     */
    RecommendationController(RecommendationGateway gateway) {
        this.gateway = gateway;
    }

    /**
     * Genera hasta cinco recomendaciones válidas para la solicitud recibida.
     *
     * @param request contexto validado del usuario o producto
     * @return identificadores únicos que existen en el catálogo, en el orden recomendado
     */
    @PostMapping(value = "/api/recommendations", consumes = "application/json", produces = "application/json")
    Response recommend(@Valid @RequestBody RecommendationRequest request) {
        List<RecommendationGateway.Product> catalog = gateway.catalog();
        Set<Long> existingIds = catalog.stream().map(RecommendationGateway.Product::id).collect(Collectors.toSet());
        List<Long> ids = gateway.propose(catalog, request).stream()
                .filter(existingIds::contains).distinct().limit(5).toList();
        return new Response(ids);
    }
}
