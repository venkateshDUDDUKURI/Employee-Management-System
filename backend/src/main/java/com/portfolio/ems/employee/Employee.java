package com.portfolio.ems.employee;

import com.portfolio.ems.common.VersionedEntity;
import com.portfolio.ems.department.Department;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "employees")
public class Employee extends VersionedEntity {
    @Column(nullable = false, length = 30, updatable = false)
    public String employeeCode;
    @Column(nullable = false, length = 80)
    public String firstName;
    @Column(nullable = false, length = 80)
    public String lastName;
    @Column(nullable = false, length = 254)
    public String email;
    @Column(length = 30)
    public String phone;
    @Column(nullable = false, length = 100)
    public String jobTitle;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    public Department department;
    @Column(nullable = false)
    public LocalDate hireDate;
    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal salary;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public EmploymentStatus status;
}
