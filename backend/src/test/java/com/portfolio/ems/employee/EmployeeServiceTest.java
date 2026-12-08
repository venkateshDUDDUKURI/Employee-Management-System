package com.portfolio.ems.employee;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.auth.*;
import com.portfolio.ems.common.*;
import com.portfolio.ems.department.*;
import com.portfolio.ems.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import static com.portfolio.ems.employee.EmployeeDtos.*;
import static com.portfolio.ems.employee.EmploymentStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmployeeServiceTest {
    private final EmployeeRepository repository = mock(EmployeeRepository.class);
    private final DepartmentRepository departments = mock(DepartmentRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final AccountService accounts = mock(AccountService.class);
    private final DatabaseLocks locks = mock(DatabaseLocks.class);
    private final EmployeeService service = new EmployeeService(repository, departments, audit, accounts, locks);
    private final CurrentUser admin = new CurrentUser(1, "admin@example.test", Role.ADMIN, null, false);
    private final CurrentUser hr = new CurrentUser(2, "hr@example.test", Role.HR, null, false);
    private final Department department = new Department();
    private final Employee employee = new Employee();

    @BeforeEach
    void fixture() {
        department.id = 1L;
        department.name = "Engineering";
        employee.id = 7L;
        employee.employeeCode = "EMP-000007";
        employee.status = ACTIVE;
        employee.version = 4;
        employee.department = department;
        when(repository.findById(7L)).thenReturn(Optional.of(employee));
    }

    @Test
    void createsAndUpdatesNormalizedContactWithoutChangingCode() {
        when(locks.nextEmployeeCode()).thenReturn("EMP-000008");
        when(departments.findById(1L)).thenReturn(Optional.of(department));
        when(repository.saveAndFlush(any(Employee.class))).thenAnswer(invocation -> {
            Employee saved = invocation.getArgument(0);
            saved.id = 8L;
            return saved;
        });
        var result = service.create(1L, new Create(" Asha ", "Sharma", " ASHA@EXAMPLE.TEST ", " ",
                "Engineer", 1L, LocalDate.of(2025, 1, 1), BigDecimal.TEN, ACTIVE));
        assertEquals("asha@example.test", result.email());
        assertEquals("Asha", result.firstName());
        assertEquals("EMP-000008", result.employeeCode());
        assertNull(result.phone());

        var update = service.update(hr, 7L, new Update("Asha", "Sharma", "new@example.test", "+91000",
                "Engineer", 1L, LocalDate.of(2025, 1, 1), BigDecimal.TEN, 4L));
        assertEquals("new@example.test", update.email());
        assertEquals("EMP-000007", update.employeeCode());
        verify(audit).record(eq(2L), eq("EMPLOYEE_UPDATED"), eq("EMPLOYEE"), eq(7L), anyString());
    }

    @Test
    void duplicateUsesNormalizedValue() {
        when(repository.existsByEmail("asha@example.test")).thenReturn(true);
        var error = assertThrows(ApiException.class, () -> service.create(1L,
                new Create("Asha", "Sharma", " ASHA@example.test ", null, "Engineer", 1L,
                        LocalDate.of(2025, 1, 1), BigDecimal.TEN, ACTIVE)));
        assertEquals("DUPLICATE_EMAIL", error.code);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void statusProtectsArchiveAndRejectsStaleOrUnchangedState() {
        assertEquals("FORBIDDEN", assertThrows(ApiException.class, () -> service.status(hr, 7L, new ChangeStatus(ARCHIVED, 4L))).code);
        assertEquals("STALE_VERSION", assertThrows(ApiException.class, () -> service.status(admin, 7L, new ChangeStatus(ARCHIVED, 3L))).code);
        assertEquals("INVALID_STATUS", assertThrows(ApiException.class, () -> service.status(hr, 7L, new ChangeStatus(ACTIVE, 4L))).code);
        assertEquals(INACTIVE, service.status(hr, 7L, new ChangeStatus(INACTIVE, 4L)).status());
        assertEquals(ARCHIVED, service.status(admin, 7L, new ChangeStatus(ARCHIVED, 4L)).status());
        verify(accounts).disableLinked(1, 7);
        assertEquals("FORBIDDEN", assertThrows(ApiException.class, () -> service.status(hr, 7L, new ChangeStatus(ACTIVE, 4L))).code);
        assertEquals(ACTIVE, service.status(admin, 7L, new ChangeStatus(ACTIVE, 4L)).status());
    }
}
