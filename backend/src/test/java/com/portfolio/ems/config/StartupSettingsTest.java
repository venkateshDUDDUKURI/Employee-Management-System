package com.portfolio.ems.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mock.env.MockEnvironment;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class StartupSettingsTest {
    @Test
    void productionRequiresStrongSecretsBeforeBeanInitialization() {
        var environment = new MockEnvironment().withProperty("spring.datasource.url", "jdbc:mysql://localhost/ems")
                .withProperty("spring.datasource.username", "ems");
        environment.setActiveProfiles("prod");
        assertThrows(IllegalStateException.class, () -> validate(environment));
        environment.setProperty("spring.datasource.password", "weak");
        assertThrows(IllegalStateException.class, () -> validate(environment));
        environment.setProperty("spring.datasource.password", UUID.randomUUID().toString());
        environment.setProperty("ems.jwt-key", Base64.getEncoder().encodeToString(new byte[32]));
        assertThrows(IllegalStateException.class, () -> validate(environment));
        environment.setProperty("ems.jwt-key", Base64.getEncoder().encodeToString(new SecureRandom().generateSeed(32)));
        assertDoesNotThrow(() -> validate(environment));
    }

    @Test
    void rejectsProfileCombinationAndHalfConfiguredBootstrap() {
        var environment = new MockEnvironment();
        environment.setActiveProfiles("dev", "prod");
        assertThrows(IllegalStateException.class, () -> validate(environment));
        environment.setActiveProfiles("dev");
        environment.setProperty("ems.bootstrap-email", "admin@example.test");
        assertThrows(IllegalStateException.class, () -> validate(environment));
        environment.setProperty("ems.bootstrap-password", "REPLACE_WITH_ADMIN_PASSWORD");
        assertThrows(IllegalStateException.class, () -> validate(environment));
        environment.setProperty("ems.bootstrap-password", UUID.randomUUID().toString());
        assertDoesNotThrow(() -> validate(environment));
    }

    private void validate(MockEnvironment environment) {
        StartupSettings.validateSettings(environment).postProcessBeanFactory(new DefaultListableBeanFactory());
    }
}
