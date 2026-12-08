package com.portfolio.ems.config;

import com.portfolio.ems.security.JwtTokens;
import com.portfolio.ems.security.PasswordPolicy;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import java.util.Locale;

@Configuration(proxyBeanMethods = false)
class StartupSettings {
    @Bean
    static BeanFactoryPostProcessor validateSettings(Environment environment) {
        return factory -> {
            boolean dev = environment.matchesProfiles("dev");
            if (dev && environment.matchesProfiles("prod")) throw new IllegalStateException("Use either the dev or prod profile.");
            if (!dev) {
                if (environment.getRequiredProperty("spring.datasource.url").isBlank() ||
                        environment.getRequiredProperty("spring.datasource.username").isBlank()) {
                    throw new IllegalStateException("Configure DB_URL and DB_USER.");
                }
                String password = environment.getRequiredProperty("spring.datasource.password");
                if (password.length() < 16 || password.toLowerCase(Locale.ROOT).startsWith("replace_with_")) {
                    throw new IllegalStateException("Set a strong DB_PASSWORD with at least 16 characters.");
                }
                JwtTokens.signingKey(environment.getRequiredProperty("ems.jwt-key"));
            }
            String email = environment.getProperty("ems.bootstrap-email", "");
            String password = environment.getProperty("ems.bootstrap-password", "");
            if (email.isBlank() != password.isBlank()) throw new IllegalStateException("Set both bootstrap administrator variables.");
            if (!password.isBlank()) configuredPassword(password);
        };
    }

    static void configuredPassword(String password) {
        PasswordPolicy.validate(password);
        if (password.startsWith("REPLACE_WITH_")) throw new IllegalStateException("Replace the placeholder account password.");
    }
}
