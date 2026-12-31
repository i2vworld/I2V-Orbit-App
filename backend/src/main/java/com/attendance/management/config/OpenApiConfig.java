package com.attendance.management.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_SCHEME = "BearerAuth";

    @Bean
    public GroupedOpenApi groundOpsOpenApi() {
        return GroupedOpenApi.builder()
                .group("groundops")
                .displayName("I2V Orbit Attendance API")
                .pathsToMatch("/api/**")
                .pathsToExclude("/api/v1/**")
                .build();
    }

    @Bean
    public OpenAPI attendanceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("I2V Orbit Attendance API")
                        .description("I2V Orbit attendance, activities, demos and admin endpoints. "
                                + "Sign in at /api/auth/login and paste the returned accessToken "
                                + "into Authorize as a Bearer token.")
                        .version("1.0.0"))
                .components(new Components().addSecuritySchemes(
                        BEARER_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
