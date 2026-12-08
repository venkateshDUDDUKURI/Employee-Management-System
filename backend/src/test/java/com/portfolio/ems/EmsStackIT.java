package com.portfolio.ems;

import com.fasterxml.jackson.databind.*;
import com.portfolio.ems.auth.*;
import com.portfolio.ems.employee.EmployeeRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.security.SecureRandom;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("dev")
class EmsStackIT {
    private static final String API = "/api/v1";
    private static final String ORIGIN = "http://localhost:8080";
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN = "admin@example.test";
    private static final String HR = "hr@example.test";
    private static final String EMPLOYEE = "employee@example.test";
    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.9");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        String key = Base64.getEncoder().encodeToString(new SecureRandom().generateSeed(32));
        registry.add("ems.jwt-key", () -> key);
        registry.add("ems.bcrypt-cost", () -> 10);
        registry.add("ems.demo-seed", () -> true);
        for (String user : List.of("ADMIN", "HR", "EMPLOYEE")) registry.add("DEMO_" + user + "_PASSWORD", () -> PASSWORD);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired UserRepository users;
    @Autowired AccountService accounts;

    @Test
    void migrationsAndAuthorization() throws Exception {
        assertEquals(2, jdbc.queryForObject("select count(*) from flyway_schema_history where success = true", Integer.class));
        mvc.perform(get(API + "/employees")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED")).andExpect(jsonPath("$.requestId").isNotEmpty());
        String employee = login(EMPLOYEE, PASSWORD).bearer();
        mvc.perform(get(API + "/employees/me").header("Authorization", employee)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha.demo@example.test")).andExpect(jsonPath("$.salary").isNumber());
        mvc.perform(get(API + "/employees/2").header("Authorization", employee)).andExpect(status().isForbidden());
        mvc.perform(get(API + "/employees").header("Authorization", employee)).andExpect(status().isForbidden());
        mvc.perform(get(API + "/departments").header("Authorization", employee)).andExpect(status().isOk());
        String hr = login(HR, PASSWORD).bearer();
        mvc.perform(get(API + "/users").header("Authorization", hr)).andExpect(status().isForbidden());
        mvc.perform(get(API + "/dashboard/summary").header("Authorization", hr)).andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedEmployees").doesNotExist()).andExpect(jsonPath("$.employeesByDepartment").isArray());
        mvc.perform(post(API + "/departments").header("Authorization", hr)).andExpect(status().isForbidden());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/employees'].post.responses['201']").exists());
    }

    @Test
    void actualCrudSearchAuditAndDatabaseConstraints() throws Exception {
        String admin = login(ADMIN, PASSWORD).bearer();
        var department = createDepartment(admin, "Integration QA");
        long departmentId = department.path("id").asLong();
        var input = employeeInput("qa.integration@example.test", departmentId);
        var created = body(mvc.perform(post(API + "/employees").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isCreated()).andExpect(header().exists("Location")).andReturn());
        long id = created.path("id").asLong();
        String resource = API + "/employees/" + id;
        mvc.perform(get(API + "/employees").header("Authorization", admin).param("search", "QA.INTEG").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].salary").doesNotExist());
        mvc.perform(get(API + "/employees").header("Authorization", admin).param("search", "%_"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(API + "/employees").header("Authorization", admin).param("sort", "salary,asc"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(API + "/employees").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post(API + "/employees").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors").isArray());
        input.put("email", " QA.INTEGRATION@EXAMPLE.TEST ");
        mvc.perform(post(API + "/employees").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isConflict());
        var constraint = assertThrows(org.springframework.dao.DataAccessException.class, () -> jdbc.update(
                "update employees set salary = -1 where id = ?", id));
        assertInstanceOf(java.sql.SQLException.class, constraint.getMostSpecificCause());
        assertEquals(3819, ((java.sql.SQLException) constraint.getMostSpecificCause()).getErrorCode());

        input.remove("status");
        input.put("version", created.path("version").asLong());
        input.put("jobTitle", "Senior QA Engineer");
        var updated = body(mvc.perform(put(resource).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.jobTitle").value("Senior QA Engineer")).andReturn());
        mvc.perform(put(resource).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
        mvc.perform(delete(resource).header("Authorization", admin).param("version", updated.path("version").asText()))
                .andExpect(status().isNoContent());
        mvc.perform(delete(API + "/departments/" + departmentId).header("Authorization", admin).param("version", "0"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DEPARTMENT_IN_USE"));
        mvc.perform(get(API + "/audit-logs").header("Authorization", admin).param("action", "EMPLOYEE_STATUS_CHANGED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[?(@.entityId == " + id + ")]").isNotEmpty());
        assertEquals("ARCHIVED", jdbc.queryForObject("select status from employees where id = ?", String.class, id));
    }

    @Test
    void departmentUpdateDeleteAndValidation() throws Exception {
        var admin = login(ADMIN, PASSWORD);
        var created = createDepartment(admin.bearer(), "Temporary QA");
        String path = API + "/departments/" + created.get("id").asLong();
        mvc.perform(get(path).header("Authorization", admin.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Temporary QA"));
        mvc.perform(put(path).header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Engineering\",\"version\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DUPLICATE_DEPARTMENT"));
        mvc.perform(put(path).header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed QA\",\"description\":\"Test department\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(delete(path).header("Authorization", admin.bearer()).param("version", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", admin.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void refreshReplayRevokesReplacementAndCrossOriginIsRejected() throws Exception {
        var loginBody = credentials(ADMIN, PASSWORD);
        mvc.perform(options(API + "/auth/login").header("Origin", "http://untrusted.example.test")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("UNTRUSTED_ORIGIN"));
        mvc.perform(post(API + "/auth/login").contentType(MediaType.APPLICATION_JSON).content(loginBody))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("UNTRUSTED_ORIGIN"));
        mvc.perform(post(API + "/auth/login").header("Origin", "http://untrusted.example.test")
                        .contentType(MediaType.APPLICATION_JSON).content(loginBody))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("UNTRUSTED_ORIGIN"));
        mvc.perform(post(API + "/auth/login").header("Origin", ORIGIN).contentType(MediaType.APPLICATION_JSON).content(credentials(ADMIN, "incorrect-password")))
                .andExpect(status().isUnauthorized());
        var login = login(ADMIN, PASSWORD);
        var rotated = mvc.perform(post(API + "/auth/refresh").header("Origin", ORIGIN).cookie(login.cookie()))
                .andExpect(status().isOk()).andReturn();
        Cookie replacement = refreshCookie(rotated);
        assertNotEquals(login.cookie().getValue(), replacement.getValue());
        mvc.perform(post(API + "/auth/refresh").header("Origin", ORIGIN).cookie(login.cookie()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(API + "/auth/refresh").header("Origin", ORIGIN).cookie(replacement))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(API + "/dashboard/summary").cookie(replacement)).andExpect(status().isUnauthorized());
        var second = login(ADMIN, PASSWORD);
        mvc.perform(post(API + "/auth/logout").header("Origin", ORIGIN).cookie(second.cookie()))
                .andExpect(status().isNoContent()).andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
        mvc.perform(post(API + "/auth/refresh").header("Origin", ORIGIN).cookie(second.cookie()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accountResetPasswordChangeAndLastAdminProtection() throws Exception {
        var admin = login(ADMIN, PASSWORD);
        var adminRecord = users.findByEmail(ADMIN).orElseThrow();
        mvc.perform(patch(API + "/users/" + adminRecord.id).header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("role", "HR").put("enabled", true).put("version", adminRecord.version).toString()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ADMIN"));
        String login = "account.security@example.test";
        accounts.seed(login, Role.HR, null, PASSWORD);
        long id = users.findByEmail(login).orElseThrow().id;
        var original = login(login, PASSWORD);
        String temporary = UUID.randomUUID().toString();
        String permanent = UUID.randomUUID().toString();
        mvc.perform(post(API + "/users/" + id + "/reset-password").header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("temporaryPassword", temporary).put("version", 0).toString()))
                .andExpect(status().isOk());
        mvc.perform(get(API + "/auth/me").header("Authorization", original.bearer())).andExpect(status().isUnauthorized());
        mvc.perform(post(API + "/auth/refresh").header("Origin", ORIGIN).cookie(original.cookie())).andExpect(status().isUnauthorized());
        var reset = login(login, temporary);
        mvc.perform(get(API + "/departments").header("Authorization", reset.bearer()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mvc.perform(post(API + "/auth/change-password").header("Authorization", reset.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("currentPassword", temporary).put("newPassword", permanent).toString()))
                .andExpect(status().isOk());
        mvc.perform(get(API + "/auth/me").header("Authorization", reset.bearer())).andExpect(status().isUnauthorized());
        var renewed = login(login, permanent);
        mvc.perform(get(API + "/departments").header("Authorization", renewed.bearer())).andExpect(status().isOk());
        long version = users.findById(id).orElseThrow().version;
        mvc.perform(patch(API + "/users/" + id).header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.createObjectNode().put("role", "HR").put("enabled", false).put("version", version).toString()))
                .andExpect(status().isOk());
        mvc.perform(get(API + "/auth/me").header("Authorization", renewed.bearer())).andExpect(status().isUnauthorized());
    }

    @Test
    void archiveDisablesLinkedLoginAndReactivationKeepsItDisabled() throws Exception {
        var admin = login(ADMIN, PASSWORD);
        var department = createDepartment(admin.bearer(), "Archive test");
        var person = body(mvc.perform(post(API + "/employees").header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(employeeInput("archive.contact@example.test", department.path("id").asLong()).toString()))
                .andExpect(status().isCreated()).andReturn());
        long id = person.path("id").asLong();
        String email = "archive.login@example.test";
        accounts.seed(email, Role.EMPLOYEE, id, PASSWORD);
        var linked = login(email, PASSWORD);
        var hr = login(HR, PASSWORD);
        String resource = API + "/employees/" + id;
        mvc.perform(patch(resource + "/status").header("Authorization", hr.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ARCHIVED\",\"version\":0}")).andExpect(status().isForbidden());
        mvc.perform(delete(resource).header("Authorization", admin.bearer()).param("version", "0")).andExpect(status().isNoContent());
        mvc.perform(get(API + "/employees/me").header("Authorization", linked.bearer())).andExpect(status().isUnauthorized());
        mvc.perform(post(API + "/auth/refresh").header("Origin", ORIGIN).cookie(linked.cookie())).andExpect(status().isUnauthorized());
        mvc.perform(patch(resource + "/status").header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACTIVE\",\"version\":1}")).andExpect(status().isOk());
        assertFalse(users.findByEmail(email).orElseThrow().enabled);
    }

    @Test
    void failedCreateRollsBackEmployeeCodeAllocation() throws Exception {
        long next = jdbc.queryForObject("select counter from application_locks where name = 'employee-code'", Long.class);
        var admin = login(ADMIN, PASSWORD);
        mvc.perform(post(API + "/employees").header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(employeeInput("rollback@example.test", Long.MAX_VALUE).toString())).andExpect(status().isNotFound());
        assertEquals(next, jdbc.queryForObject("select counter from application_locks where name = 'employee-code'", Long.class));
        assertFalse(employeeRepository.existsByEmail("rollback@example.test"));
    }

    @Test
    void adminCanProvisionAnAccountAndHrCannotEscalate() throws Exception {
        var admin = login(ADMIN, PASSWORD);
        var hr = login(HR, PASSWORD);
        String address = "provisioned.hr@example.test";
        String temporary = UUID.randomUUID().toString();
        var input = mapper.createObjectNode().put("email", " Provisioned.HR@example.test ").put("role", "HR")
                .put("temporaryPassword", temporary);
        mvc.perform(post(API + "/users").header("Authorization", hr.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isForbidden());
        var result = mvc.perform(post(API + "/users").header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(address)).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.mustChangePassword").value(true)).andReturn();
        mvc.perform(get(result.getResponse().getHeader("Location")).header("Authorization", admin.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(address));
        mvc.perform(post(API + "/users").header("Authorization", admin.bearer()).contentType(MediaType.APPLICATION_JSON)
                .content(input.toString())).andExpect(status().isConflict());
        var newSession = login(address, temporary);
        mvc.perform(get(API + "/auth/me").header("Authorization", newSession.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mustChangePassword").value(true));
        mvc.perform(get(API + "/users").header("Authorization", admin.bearer()).param("size", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void concurrentChangesKeepOneAdministratorEnabled() throws Exception {
        String second = "second.admin@example.test";
        accounts.seed(second, Role.ADMIN, null, PASSWORD);
        var original = users.findByEmail(ADMIN).orElseThrow();
        var other = users.findByEmail(second).orElseThrow();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var start = new java.util.concurrent.CountDownLatch(1);
            var first = pool.submit(() -> disableAdministrator(start, original.id, original.version));
            var next = pool.submit(() -> disableAdministrator(start, other.id, other.version));
            start.countDown();
            assertEquals(Set.of("DISABLED", "LAST_ADMIN"), Set.of(first.get(), next.get()));
        } finally {
            var restored = users.findById(original.id).orElseThrow();
            accounts.change(restored.id, restored.id, new AuthDtos.ChangeAccount(Role.ADMIN, true, restored.version));
            var auxiliary = users.findById(other.id).orElseThrow();
            accounts.change(restored.id, auxiliary.id, new AuthDtos.ChangeAccount(Role.ADMIN, false, auxiliary.version));
        }
    }

    private String disableAdministrator(java.util.concurrent.CountDownLatch start, long id, long version) throws InterruptedException {
        start.await();
        try {
            accounts.change(id, id, new AuthDtos.ChangeAccount(Role.ADMIN, false, version));
            return "DISABLED";
        } catch (com.portfolio.ems.common.ApiException conflict) {
            return conflict.code;
        }
    }

    private JsonNode createDepartment(String bearer, String name) throws Exception {
        return body(mvc.perform(post(API + "/departments").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.createObjectNode().put("name", name).toString())).andExpect(status().isCreated()).andReturn());
    }

    private com.fasterxml.jackson.databind.node.ObjectNode employeeInput(String email, long departmentId) {
        return mapper.createObjectNode().put("firstName", "Asha").put("lastName", "Tester")
                .put("email", email).put("jobTitle", "QA Engineer").put("departmentId", departmentId)
                .put("hireDate", "2025-01-14").put("salary", 600000).put("status", "ACTIVE");
    }

    private record Session(String bearer, Cookie cookie) {}

    private Session login(String email, String password) throws Exception {
        var result = mvc.perform(post(API + "/auth/login").header("Origin", ORIGIN).contentType(MediaType.APPLICATION_JSON)
                .content(credentials(email, password))).andExpect(status().isOk()).andReturn();
        return new Session("Bearer " + body(result).path("accessToken").asText(), refreshCookie(result));
    }

    private String credentials(String email, String password) {
        return mapper.createObjectNode().put("email", email).put("password", password).toString();
    }

    private static Cookie refreshCookie(MvcResult result) {
        String header = Objects.requireNonNull(result.getResponse().getHeader("Set-Cookie"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("SameSite=Strict"));
        return new Cookie("ems_refresh", header.substring("ems_refresh=".length(), header.indexOf(';')));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString());
    }
}
