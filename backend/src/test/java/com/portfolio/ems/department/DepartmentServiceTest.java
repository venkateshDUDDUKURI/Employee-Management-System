package com.portfolio.ems.department;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.common.ApiException;
import com.portfolio.ems.employee.EmployeeRepository;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DepartmentServiceTest {
    @Test
    void preservesReferencedDepartmentAndRejectsStaleDelete() {
        var departments = mock(DepartmentRepository.class);
        var employees = mock(EmployeeRepository.class);
        var audit = mock(AuditService.class);
        var service = new DepartmentService(departments, employees, audit);
        var department = new Department();
        department.id = 5L;
        department.version = 3L;
        when(departments.findById(5L)).thenReturn(Optional.of(department));
        when(employees.existsByDepartmentId(5L)).thenReturn(true);

        assertEquals("STALE_VERSION", assertThrows(ApiException.class, () -> service.delete(1, 5, 2)).code);
        assertEquals("DEPARTMENT_IN_USE", assertThrows(ApiException.class, () -> service.delete(1, 5, 3)).code);
        verify(departments, never()).delete(any());
        verifyNoInteractions(audit);
    }
}
