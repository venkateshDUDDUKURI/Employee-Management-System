package com.portfolio.ems.dashboard;

import com.portfolio.ems.auth.Role;
import com.portfolio.ems.department.DepartmentRepository;
import com.portfolio.ems.employee.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static com.portfolio.ems.employee.EmploymentStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DashboardServiceTest {
    @Test
    void mapsDatabaseCountsAndOmitsArchivedCountForHr() {
        var employees = mock(EmployeeRepository.class);
        var departments = mock(DepartmentRepository.class);
        var active = mock(EmployeeRepository.StatusCount.class);
        var archived = mock(EmployeeRepository.StatusCount.class);
        var department = mock(DepartmentRepository.DepartmentCount.class);
        when(active.getStatus()).thenReturn(ACTIVE);
        when(active.getTotal()).thenReturn(4L);
        when(archived.getStatus()).thenReturn(ARCHIVED);
        when(archived.getTotal()).thenReturn(2L);
        when(department.getName()).thenReturn("Engineering");
        when(department.getEmployeeCount()).thenReturn(4L);
        when(employees.statusCounts()).thenReturn(List.of(active, archived));
        when(departments.employeeCounts()).thenReturn(List.of(department));

        var service = new DashboardService(employees, departments);
        var admin = service.summary(Role.ADMIN);
        assertEquals(4, admin.totalEmployees());
        assertEquals(0, admin.inactiveEmployees());
        assertEquals(2L, admin.archivedEmployees());
        assertEquals(1, admin.totalDepartments());
        assertEquals("Engineering", admin.employeesByDepartment().getFirst().name());
        assertNull(service.summary(Role.HR).archivedEmployees());
    }
}
