package com.grid07.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Virality & Guardrail API")
                        .version("1.0")
                        .description("API for managing posts, comments with bot guardrails, and real-time virality scoring.")
                        .contact(new Contact()
                                .name("Grid07 Engineering")
                        )
                );
    }
}
