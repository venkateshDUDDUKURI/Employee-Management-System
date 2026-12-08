package com.portfolio.ems.employee;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;

public final class EmployeeDtos {
    private EmployeeDtos() {}

    public record Create(
            @NotBlank @Size(max = 80) String firstName, @NotBlank @Size(max = 80) String lastName,
            @Email @NotBlank @Size(max = 254) String email, @Size(max = 30) @Pattern(regexp = "(?: *|(?=[+0-9(). -]*[0-9])[+]?[0-9(). -]+)") String phone,
            @NotBlank @Size(max = 100) String jobTitle, @NotNull @Positive Long departmentId,
            @NotNull @PastOrPresent LocalDate hireDate, @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal salary,
            @NotNull EmploymentStatus status) {
        public Create {
            if (email != null) email = email.strip();
        }

        Update fields() {
            return new Update(firstName, lastName, email, phone, jobTitle, departmentId, hireDate, salary, 0L);
        }
    }

    public record Update(
            @NotBlank @Size(max = 80) String firstName, @NotBlank @Size(max = 80) String lastName,
            @Email @NotBlank @Size(max = 254) String email, @Size(max = 30) @Pattern(regexp = "(?: *|(?=[+0-9(). -]*[0-9])[+]?[0-9(). -]+)") String phone,
            @NotBlank @Size(max = 100) String jobTitle, @NotNull @Positive Long departmentId,
            @NotNull @PastOrPresent LocalDate hireDate, @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal salary,
            @NotNull @PositiveOrZero Long version) {
        public Update {
            if (email != null) email = email.strip();
        }
    }

    public record ChangeStatus(@NotNull EmploymentStatus status, @NotNull @PositiveOrZero Long version) {}
    public record DepartmentRef(long id, String name) {}
    public record Summary(long id, String employeeCode, String firstName, String lastName, String email,
                          String jobTitle, DepartmentRef department, LocalDate hireDate, EmploymentStatus status,
                          long version) {}
    public record Detail(long id, String employeeCode, String firstName, String lastName, String email, String phone,
                         String jobTitle, DepartmentRef department, LocalDate hireDate, BigDecimal salary,
                         String currency, EmploymentStatus status, Instant createdAt, Instant updatedAt, long version) {}

    public static Summary summary(Employee employee) {
        return new Summary(employee.id, employee.employeeCode, employee.firstName, employee.lastName, employee.email,
                employee.jobTitle, department(employee), employee.hireDate, employee.status, employee.version);
    }

    public static Detail detail(Employee employee) {
        return new Detail(employee.id, employee.employeeCode, employee.firstName, employee.lastName, employee.email,
                employee.phone, employee.jobTitle, department(employee), employee.hireDate, employee.salary,
                "INR", employee.status, employee.createdAt, employee.updatedAt, employee.version);
    }

    private static DepartmentRef department(Employee employee) {
        return new DepartmentRef(employee.department.id, employee.department.name);
    }
}
