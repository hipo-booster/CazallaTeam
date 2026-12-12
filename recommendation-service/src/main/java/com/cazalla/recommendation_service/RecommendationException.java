package com.cazalla.recommendation_service;

class RecommendationException extends RuntimeException {
    enum Code { CATALOG_ERROR, PROVIDER_ERROR, INVALID_MODEL_RESPONSE }

    private final Code code;

    /**
     * Crea una excepción de dominio asociada a una operación de recomendación.
     *
     * @param code categoría estable del error producido
     * @param message descripción segura que puede devolverse al cliente
     */
    RecommendationException(Code code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * Obtiene la categoría estable del error.
     *
     * @return código del error
     */
    Code code() {
        return code;
    }
}
