package com.portfolio.ems.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.ems.auth.AccountService;
import com.portfolio.ems.common.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.CorsFilter;
import java.io.IOException;
import java.net.URI;
import java.util.*;

@Configuration
public class SecurityConfig {
    private static final String AUTH = "/api/v1/auth/";
    private static final String EMPLOYEES = "/api/v1/employees";
    private static final String DEPARTMENTS = "/api/v1/departments";
    private static final Set<String> COOKIE_ROUTES = Set.of(AUTH + "login", AUTH + "refresh", AUTH + "logout");

    @Bean
    PasswordEncoder passwordEncoder(@Value("${ems.bcrypt-cost}") int cost) {
        if (cost < 10 || cost > 16) throw new IllegalStateException("BCRYPT_COST must be between 10 and 16.");
        return new BCryptPasswordEncoder(cost);
    }

    @Bean
    CorsConfigurationSource corsOrigins(@Value("${ems.origins}") String rawOrigins,
                                        @Value("${ems.secure-cookie}") boolean secure) {
        var origins = Arrays.stream(rawOrigins.split(",")).map(String::strip).toList();
        if (origins.isEmpty() || origins.stream().anyMatch(value -> !value.equals(origin(value)) || (secure && !value.startsWith("https://")))) {
            throw new IllegalStateException("ALLOWED_ORIGINS must contain explicit origins. Production requires HTTPS.");
        }
        var policy = new CorsConfiguration();
        policy.setAllowedOrigins(origins);
        policy.setAllowCredentials(true);
        policy.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        policy.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        policy.setExposedHeaders(List.of("Location", "X-Request-Id"));
        return request -> {
            // Route unauthorized origins through the ProblemDetail handlers for API requests.
            String supplied = request.getHeader("Origin");
            return supplied == null || origins.contains(supplied) || CorsUtils.isPreFlightRequest(request) ? policy : null;
        };
    }

    @Bean
    WebSecurityCustomizer rejectedRequests(ObjectMapper mapper) {
        return web -> web.requestRejectedHandler((request, response, error) ->
                Problems.write(mapper, response, ApiException.bad("The request path or headers are invalid.")));
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, ObjectMapper mapper, JwtTokens jwt, AccountService accounts,
                                 CorsConfigurationSource corsOrigins, @Value("${ems.origins}") String allowed) throws Exception {
        var origins = Arrays.stream(allowed.split(",")).map(String::strip).collect(java.util.stream.Collectors.toUnmodifiableSet());
        var corsFilter = new CorsFilter(corsOrigins);
        corsFilter.setCorsProcessor(new DefaultCorsProcessor() {
            @Override
            protected void rejectRequest(ServerHttpResponse response) throws IOException {
                if (response instanceof ServletServerHttpResponse servlet) {
                    Problems.write(mapper, servlet.getServletResponse(),
                            new ApiException(HttpStatus.FORBIDDEN, "UNTRUSTED_ORIGIN", "The cross-origin request is not allowed."));
                } else {
                    super.rejectRequest(response);
                }
            }
        });
        return http
                .csrf(csrf -> csrf.disable())
                .addFilterAt(corsFilter, CorsFilter.class)
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives("frame-ancestors 'none'; object-src 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, error) -> Problems.write(mapper, response, ApiException.unauthorized()))
                        .accessDeniedHandler((request, response, error) -> Problems.write(mapper, response, ApiException.forbidden())))
                .addFilterBefore(new ApiAuthentication(mapper, jwt, accounts, origins), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness",
                                "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers(HttpMethod.POST, AUTH + "login", AUTH + "refresh", AUTH + "logout").permitAll()
                        .requestMatchers(HttpMethod.GET, AUTH + "me", EMPLOYEES + "/me", DEPARTMENTS, DEPARTMENTS + "/*").authenticated()
                        .requestMatchers(HttpMethod.POST, AUTH + "change-password").authenticated()
                        .requestMatchers("/api/v1/users", "/api/v1/users/**", "/api/v1/audit-logs").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, EMPLOYEES + "/*").hasRole("ADMIN")
                        .requestMatchers(EMPLOYEES, EMPLOYEES + "/**", "/api/v1/dashboard/summary").hasAnyRole("ADMIN", "HR")
                        .requestMatchers(DEPARTMENTS, DEPARTMENTS + "/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .build();
    }

    static String origin(String value) {
        try {
            var uri = URI.create(value);
            if (!Set.of("http", "https").contains(Objects.toString(uri.getScheme(), "")) ||
                    uri.getHost() == null || uri.getRawUserInfo() != null) return null;
            return uri.getScheme() + "://" + uri.getRawAuthority();
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private static class ApiAuthentication extends OncePerRequestFilter {
        private final ObjectMapper mapper;
        private final JwtTokens jwt;
        private final AccountService accounts;
        private final Set<String> origins;

        ApiAuthentication(ObjectMapper mapper, JwtTokens jwt, AccountService accounts, Set<String> origins) {
            this.mapper = mapper;
            this.jwt = jwt;
            this.accounts = accounts;
            this.origins = origins;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String path = request.getServletPath();
            if (path.isEmpty()) path = request.getRequestURI().substring(request.getContextPath().length());
            try {
                if (request.getMethod().equals("POST") && COOKIE_ROUTES.contains(path)) {
                    String supplied = request.getHeader("Origin");
                    if (supplied == null && request.getHeader("Referer") != null) supplied = origin(request.getHeader("Referer"));
                    if (supplied == null || !origins.contains(supplied)) {
                        throw new ApiException(HttpStatus.FORBIDDEN, "UNTRUSTED_ORIGIN", "A trusted request origin is required.");
                    }
                } else if (path.startsWith("/api/")) {
                    String bearer = request.getHeader("Authorization");
                    if (bearer != null) {
                        if (!bearer.startsWith("Bearer ") || bearer.length() > 4096) throw ApiException.unauthorized();
                        var decoded = jwt.decode(bearer.substring(7));
                        var version = decoded.getClaim("ver");
                        if (!(version instanceof Number number)) throw ApiException.unauthorized();
                        var user = accounts.authenticate(Long.parseLong(decoded.getSubject()), number.longValue());
                        if (user.mustChangePassword() && !path.equals(AUTH + "me") && !path.equals(AUTH + "change-password")) {
                            throw new ApiException(HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED", "Change your temporary password to continue.");
                        }
                        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))));
                    }
                }
            } catch (JwtException | NumberFormatException error) {
                Problems.write(mapper, response, ApiException.unauthorized());
                return;
            } catch (ApiException error) {
                Problems.write(mapper, response, error);
                return;
            } catch (RuntimeException error) {
                org.slf4j.LoggerFactory.getLogger(SecurityConfig.class).atError()
                        .addKeyValue("requestId", RequestContext.id()).addKeyValue("exception", error.getClass().getName())
                        .log("Authentication processing failed");
                Problems.write(mapper, response,
                        new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred."));
                return;
            }
            chain.doFilter(request, response);
        }
    }
}
