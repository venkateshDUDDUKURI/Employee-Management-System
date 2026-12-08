package com.portfolio.ems.employee;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.auth.*;
import com.portfolio.ems.common.*;
import com.portfolio.ems.department.DepartmentRepository;
import com.portfolio.ems.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.portfolio.ems.employee.EmployeeDtos.*;
import static com.portfolio.ems.employee.EmploymentStatus.*;

@Service
public class EmployeeService {
    private static final Set<String> SORT_FIELDS = Set.of("id", "lastName", "firstName", "employeeCode", "hireDate", "email", "jobTitle", "status");
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final AuditService audit;
    private final AccountService accounts;
    private final DatabaseLocks locks;

    public EmployeeService(EmployeeRepository employees, DepartmentRepository departments, AuditService audit,
                           AccountService accounts, DatabaseLocks locks) {
        this.employees = employees;
        this.departments = departments;
        this.audit = audit;
        this.accounts = accounts;
        this.locks = locks;
    }

    @Transactional(readOnly = true)
    public Paging.Envelope<Summary> list(CurrentUser actor, int page, int size, String sort, String search,
                                          Long departmentId, EmploymentStatus status) {
        if (status == ARCHIVED && actor.role() != Role.ADMIN) throw ApiException.forbidden();
        String term = search.strip().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return Paging.map(employees.search(departmentId, status, "%" + term + "%", Paging.request(page, size, sort, SORT_FIELDS)),
                EmployeeDtos::summary);
    }

    @Transactional(readOnly = true)
    public Detail get(CurrentUser actor, long id) {
        var employee = require(id);
        if (employee.status == ARCHIVED && actor.role() != Role.ADMIN) throw ApiException.missing("Employee");
        return detail(employee);
    }

    @Transactional(readOnly = true)
    public Detail profile(CurrentUser actor) {
        if (actor.employeeId() == null) throw ApiException.missing("Linked employee profile");
        var employee = require(actor.employeeId());
        if (employee.status == ARCHIVED) throw ApiException.missing("Employee");
        return detail(employee);
    }

    @Transactional
    public Detail create(Long actor, Create input) {
        if (input.status() == ARCHIVED) throw invalidStatus();
        var employee = new Employee();
        employee.employeeCode = locks.nextEmployeeCode();
        employee.status = input.status();
        apply(employee, input.fields());
        employees.saveAndFlush(employee);
        audit.record(actor, "EMPLOYEE_CREATED", "EMPLOYEE", employee.id, "Created an employee record.");
        return detail(employee);
    }

    @Transactional
    public Detail update(CurrentUser actor, long id, Update input) {
        var employee = require(id);
        if (employee.status == ARCHIVED) throw invalidStatus();
        employee.requireVersion(input.version());
        apply(employee, input);
        employees.flush();
        audit.record(actor.id(), "EMPLOYEE_UPDATED", "EMPLOYEE", id, "Updated an employee record.");
        return detail(employee);
    }

    @Transactional
    public Detail status(CurrentUser actor, long id, ChangeStatus input) {
        locks.accountState();
        var employee = require(id);
        if ((employee.status == ARCHIVED || input.status() == ARCHIVED) && actor.role() != Role.ADMIN) {
            throw ApiException.forbidden();
        }
        employee.requireVersion(input.version());
        if (employee.status == input.status()) throw invalidStatus();
        if (input.status() == ARCHIVED) accounts.disableLinked(actor.id(), id);
        employee.status = input.status();
        employees.flush();
        audit.record(actor.id(), "EMPLOYEE_STATUS_CHANGED", "EMPLOYEE", id, "Changed employment status to " + input.status() + ".");
        return detail(employee);
    }

    private Employee require(long id) {
        return employees.findById(id).orElseThrow(() -> ApiException.missing("Employee"));
    }

    private void apply(Employee employee, Update input) {
        String email = Inputs.verifiedEmail(input.email());
        boolean duplicate = employee.id == null ? employees.existsByEmail(email) : employees.existsByEmailAndIdNot(email, employee.id);
        if (duplicate) throw ApiException.conflict("DUPLICATE_EMAIL", "That employee contact email is already in use.");
        employee.firstName = input.firstName().strip();
        employee.lastName = input.lastName().strip();
        employee.email = email;
        employee.phone = Inputs.nullableText(input.phone());
        employee.jobTitle = input.jobTitle().strip();
        employee.department = departments.findById(input.departmentId()).orElseThrow(() -> ApiException.missing("Department"));
        employee.hireDate = input.hireDate();
        employee.salary = input.salary();
    }

    private ApiException invalidStatus() {
        return ApiException.conflict("INVALID_STATUS", "The requested operation is invalid for this employment status.");
    }
}
