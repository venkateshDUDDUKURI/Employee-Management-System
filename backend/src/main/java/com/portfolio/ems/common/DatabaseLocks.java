package com.portfolio.ems.common;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseLocks {
    private final JdbcTemplate jdbc;

    public DatabaseLocks(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void accountState() {
        jdbc.queryForObject("select counter from application_locks where name = 'account-state' for update", Long.class);
    }

    public boolean demoAlreadySeeded() {
        return jdbc.queryForObject("select counter from application_locks where name = 'demo-seed' for update", Long.class) > 0;
    }

    public void markDemoSeeded() {
        jdbc.update("update application_locks set counter = 1 where name = 'demo-seed'");
    }

    public String nextEmployeeCode() {
        long next = jdbc.queryForObject("select counter from application_locks where name = 'employee-code' for update", Long.class) + 1;
        jdbc.update("update application_locks set counter = ? where name = 'employee-code'", next);
        return "EMP-%06d".formatted(next);
    }
}
