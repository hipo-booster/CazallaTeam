package com.cazalla.recommendation_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class RecommendationServiceApplication {

	/**
	 * Inicia la aplicación Spring Boot y sus componentes configurados.
	 *
	 * @param args argumentos de línea de comandos proporcionados al iniciar el servicio
	 */
	public static void main(String[] args) {
		SpringApplication.run(RecommendationServiceApplication.class, args);
	}

}
