package com.cazalla.recommendation_service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class RecommendationErrors {
    private static final Logger LOG = LoggerFactory.getLogger(RecommendationErrors.class);

    record ErrorResponse(String code, String message) {}

    /**
     * Convierte los fallos de servicios upstream en una respuesta HTTP 502 segura.
     *
     * @param e excepción producida al consultar o interpretar un servicio externo
     * @return respuesta con el código y mensaje controlado del fallo
     */
    @ExceptionHandler(RecommendationException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    ErrorResponse upstream(RecommendationException e) {
        LOG.warn("Recommendation failed: {} - {}", e.code(), e.getMessage());
        return new ErrorResponse(e.code().name(), e.getMessage());
    }

    /**
     * Convierte errores de validación o JSON mal formado en una respuesta HTTP 400.
     *
     * @return respuesta que indica que la solicitud no cumple el contrato
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse invalidRequest() {
        return new ErrorResponse("INVALID_REQUEST", "Request does not satisfy the recommendations contract");
    }
}
