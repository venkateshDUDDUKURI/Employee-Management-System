package com.portfolio.ems.config;

import com.portfolio.ems.auth.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class Bootstrap implements ApplicationRunner {
    private final Environment environment;
    private final DemoSeed demo;
    private final AccountService accounts;

    public Bootstrap(Environment environment, DemoSeed demo, AccountService accounts) {
        this.environment = environment;
        this.demo = demo;
        this.accounts = accounts;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean dev = environment.matchesProfiles("dev");
        String email = environment.getProperty("ems.bootstrap-email", "");
        String password = environment.getProperty("ems.bootstrap-password", "");
        if (!email.isBlank() || !password.isBlank()) {
            accounts.bootstrap(email, password);
        }
        if (dev && environment.getProperty("ems.demo-seed", Boolean.class, false)) seed();
    }

    private void seed() {
        String admin = environment.getRequiredProperty("DEMO_ADMIN_PASSWORD");
        String hr = environment.getRequiredProperty("DEMO_HR_PASSWORD");
        String employee = environment.getRequiredProperty("DEMO_EMPLOYEE_PASSWORD");
        for (String password : List.of(admin, hr, employee)) StartupSettings.configuredPassword(password);
        demo.seed(admin, hr, employee);
    }
}
