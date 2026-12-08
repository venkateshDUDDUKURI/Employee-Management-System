package com.portfolio.ems.department;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.common.*;
import com.portfolio.ems.employee.EmployeeRepository;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;

@Service
public class DepartmentService {
    public record Create(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description) {}
    public record Update(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description,
                         @NotNull @PositiveOrZero Long version) {}
    public record View(long id, String name, String description, Instant createdAt, Instant updatedAt, long version) {}

    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final AuditService audit;

    public DepartmentService(DepartmentRepository departments, EmployeeRepository employees, AuditService audit) {
        this.departments = departments;
        this.employees = employees;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<View> list() {
        return departments.findAllByOrderByNameAscIdAsc().stream().map(DepartmentService::view).toList();
    }

    @Transactional(readOnly = true)
    public View get(long id) {
        return view(require(id));
    }

    @Transactional
    public View create(Long actor, Create input) {
        String name = input.name().strip();
        if (departments.existsByName(name)) throw duplicate();
        var department = new Department();
        department.name = name;
        department.description = Inputs.nullableText(input.description());
        departments.saveAndFlush(department);
        audit.record(actor, "DEPARTMENT_CREATED", "DEPARTMENT", department.id, "Created a department.");
        return view(department);
    }

    @Transactional
    public View update(long actor, long id, Update input) {
        var department = require(id);
        department.requireVersion(input.version());
        String name = input.name().strip();
        if (departments.existsByNameAndIdNot(name, id)) throw duplicate();
        department.name = name;
        department.description = Inputs.nullableText(input.description());
        departments.flush();
        audit.record(actor, "DEPARTMENT_UPDATED", "DEPARTMENT", id, "Updated a department.");
        return view(department);
    }

    @Transactional
    public void delete(long actor, long id, long version) {
        var department = require(id);
        department.requireVersion(version);
        if (employees.existsByDepartmentId(id)) {
            throw ApiException.conflict("DEPARTMENT_IN_USE", "Move all employees out of this department before deleting it.");
        }
        departments.delete(department);
        departments.flush();
        audit.record(actor, "DEPARTMENT_DELETED", "DEPARTMENT", id, "Deleted a department.");
    }

    private Department require(long id) {
        return departments.findById(id).orElseThrow(() -> ApiException.missing("Department"));
    }

    private ApiException duplicate() {
        return ApiException.conflict("DUPLICATE_DEPARTMENT", "That department name is already in use.");
    }

    private static View view(Department department) {
        return new View(department.id, department.name, department.description, department.createdAt, department.updatedAt, department.version);
    }
}
