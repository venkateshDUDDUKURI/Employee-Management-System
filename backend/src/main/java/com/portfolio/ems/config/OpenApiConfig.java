package com.portfolio.ems.config;

import com.fasterxml.jackson.databind.*;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.*;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import java.io.IOException;
import java.util.*;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI emsApi() {
        return new OpenAPI().info(new Info().title("Employee Management System").version("1.0")
                        .description("REST API for employee administration. Sign in to obtain a bearer token. "
                                + "Login, refresh and logout require a trusted Origin, including when used from an API client."))
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }

    @Bean
    OpenApiCustomizer examples(ObjectMapper mapper) throws IOException {
        JsonNode documentation;
        try (var source = new ClassPathResource("openapi-examples.json").getInputStream()) {
            documentation = mapper.readTree(source);
        }
        return api -> api.getPaths().forEach((path, routes) -> routes.readOperationsMap().forEach((method, operation) -> {
            var sample = documentation.path(method.name() + " " + path);
            var codes = new LinkedHashSet<>(List.of(400, 401, 403, 500));
            if (path.contains("{id}") || path.endsWith("/employees/me")) codes.add(404);
            if (Set.of(PathItem.HttpMethod.POST, PathItem.HttpMethod.PATCH, PathItem.HttpMethod.PUT, PathItem.HttpMethod.DELETE).contains(method)
                    && !path.startsWith("/api/v1/auth")) codes.add(409);
            if (path.endsWith("/login")) codes.add(429);
            if (operation.getRequestBody() != null) codes.add(415);
            for (int status : codes) {
                var problem = documentation.path("errors").path(Integer.toString(status));
                operation.getResponses().addApiResponse(Integer.toString(status), new ApiResponse()
                        .description(problem.path("title").asText())
                        .content(new Content().addMediaType("application/problem+json", new MediaType()
                                .schema(new ObjectSchema()).example(mapper.convertValue(problem, Object.class)))));
            }
            boolean cookieRoute = Set.of("/api/v1/auth/login", "/api/v1/auth/logout", "/api/v1/auth/refresh").contains(path);
            if (cookieRoute) operation.addParametersItem(new Parameter().in("header").name("Origin")
                    .description("A trusted Origin or Referer is required. Browsers supply this automatically.")
                    .schema(new StringSchema()).example("http://localhost:8080"));
            else operation.addSecurityItem(new SecurityRequirement().addList("bearer"));
            if (operation.getRequestBody() != null && sample.has("request")) {
                operation.getRequestBody().getContent().values().forEach(type -> type.addExamples("example",
                        new Example().value(mapper.convertValue(sample.path("request"), Object.class))));
            }
            String status = sample.path("status").asText("200");
            if (!status.equals("200")) {
                ApiResponse prior = operation.getResponses().remove("200");
                operation.getResponses().addApiResponse(status, prior == null ? new ApiResponse().description("Success") : prior);
            }
            var success = operation.getResponses().get(status);
            if (success != null && status.equals("204")) success.content(null);
            if (success != null && status.equals("201")) success.addHeaderObject("Location",
                    new io.swagger.v3.oas.models.headers.Header().description("Path to the created resource").schema(new StringSchema()));
            if (success != null && success.getContent() != null && sample.has("response")) {
                success.getContent().values().forEach(type -> type.addExamples("example",
                        new Example().value(mapper.convertValue(sample.path("response"), Object.class))));
            }
        }));
    }
}
