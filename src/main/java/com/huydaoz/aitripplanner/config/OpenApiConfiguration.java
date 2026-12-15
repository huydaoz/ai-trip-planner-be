package com.huydaoz.aitripplanner.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
    @Bean
    public OpenAPI aiTripPlannerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI Trip Planner API")
                        .version("v1")
                        .description("""
                                API for place discovery, guest and account trip buckets,
                                itinerary planning, AI suggestions, and public trip sharing.
                                All API responses use the ApiResponse envelope.
                                """))
                .components(new Components()
                        .addSecuritySchemes("Bearer Authentication", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        .addSecuritySchemes("Guest Session Key", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Session-Key")));
    }
}
