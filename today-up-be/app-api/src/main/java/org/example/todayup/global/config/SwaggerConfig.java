package org.example.todayup.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Today Up API")
                        .version("v1.0.0")
                        .description("Today Up API documentation."))
                .addServersItem(new Server().url("/"))
                .components(new Components().addSecuritySchemes("Authorization", jwtScheme()))
                .addSecurityItem(new SecurityRequirement().addList("Authorization"));
    }

    private SecurityScheme jwtScheme() {
        return new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .description("Input the JWT access token. Example: Bearer ey...");
    }

    @Bean
    public GroupedOpenApi publicApi() {
        return GroupedOpenApi.builder()
                .group("1_public")
                .packagesToScan("org.example.todayup")
                .pathsToMatch("/**")
                .build();
    }
}
