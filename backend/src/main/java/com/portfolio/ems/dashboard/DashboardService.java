package com.portfolio.ems.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.portfolio.ems.auth.Role;
import com.portfolio.ems.department.DepartmentRepository;
import com.portfolio.ems.employee.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.portfolio.ems.employee.EmploymentStatus.*;

@Service
public class DashboardService {
    public record DepartmentCount(long id, String name, long employeeCount) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Summary(long totalEmployees, long activeEmployees, long inactiveEmployees, Long archivedEmployees,
                          long totalDepartments, List<DepartmentCount> employeesByDepartment,
                          List<EmployeeDtos.Summary> recentHires) {}

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    public DashboardService(EmployeeRepository employees, DepartmentRepository departments) {
        this.employees = employees;
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public Summary summary(Role role) {
        var counts = new EnumMap<EmploymentStatus, Long>(EmploymentStatus.class);
        employees.statusCounts().forEach(count -> counts.put(count.getStatus(), count.getTotal()));
        long active = counts.getOrDefault(ACTIVE, 0L);
        long inactive = counts.getOrDefault(INACTIVE, 0L);
        var distribution = departments.employeeCounts().stream()
                .map(count -> new DepartmentCount(count.getId(), count.getName(), count.getEmployeeCount())).toList();
        var hires = employees.findTop5ByStatusNotOrderByHireDateDescIdDesc(ARCHIVED).stream().map(EmployeeDtos::summary).toList();
        return new Summary(active + inactive, active, inactive, role == Role.ADMIN ? counts.getOrDefault(ARCHIVED, 0L) : null,
                distribution.size(), distribution, hires);
    }
}
