package com.cazalla.recommendation_service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.type.LogicalType;

@Configuration
@EnableConfigurationProperties(RecommendationConfiguration.Settings.class)
class RecommendationConfiguration {
    @Validated
    @ConfigurationProperties("recommendation")
    record Settings(@NotNull URI commerceBaseUrl, @NotNull URI llmBaseUrl,
                    @NotBlank String llmModel, @NotBlank String llmApiKey) {}

    /**
     * Construye el mapeador JSON usado por la aplicación y sus solicitudes externas.
     *
     * @return mapeador con manejo estricto de tipos y campos desconocidos tolerados
     */
    @Bean
    JsonMapper jsonMapper() {
        return JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .withCoercionConfig(LogicalType.Integer, config -> config
                        .setCoercion(CoercionInputShape.String, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail))
                .build();
    }

    /**
     * Construye el cliente HTTP compartido para llamadas a servicios upstream.
     *
     * @return cliente HTTP con un límite de tiempo para establecer conexiones
     */
    @Bean
    HttpClient upstreamHttpClient() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }
}
