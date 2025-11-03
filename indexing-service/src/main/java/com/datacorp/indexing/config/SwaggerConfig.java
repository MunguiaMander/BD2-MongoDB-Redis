package com.datacorp.indexing.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI/Swagger de la API.
 * http://localhost:8080/swagger-ui.html
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("DataCorp Indexing Service API")
                        .version("1.0.0")
                        .description("Sistema de indexación y búsqueda de productos con MongoDB y Redis")
                        .contact(new Contact()
                                .name("DataCorp Solutions")
                                .url("https://datacorp.com")
                        )
                );
    }
}