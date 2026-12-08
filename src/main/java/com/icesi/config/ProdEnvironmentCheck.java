package com.icesi.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.util.List;

/**
 * Detiene el arranque en prod si falta una variable obligatoria, nombrándola. Corre antes de crear cualquier bean:
 * sin esta comprobación un {@code ${DB_URL}} sin resolver fallaría con un error de conexión que no la menciona.
 */
@Configuration
@Profile("prod")
public class ProdEnvironmentCheck {

    static final List<String> REQUIRED = List.of("DB_URL", "DB_USER", "DB_PASSWORD", "JWT_SECRET");

    @Bean
    static BeanFactoryPostProcessor requiredVariablesCheck(Environment environment) {
        return beanFactory -> {
            List<String> missing = REQUIRED.stream()
                    .filter(name -> environment.getProperty(name, "").isBlank())
                    .toList();
            if (!missing.isEmpty()) {
                throw new IllegalStateException("Missing required environment variables for the prod profile: "
                        + String.join(", ", missing));
            }
        };
    }
}
