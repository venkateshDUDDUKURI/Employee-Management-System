package com.portfolio.ems.auth;

import com.portfolio.ems.common.VersionedEntity;
import com.portfolio.ems.employee.Employee;
import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class UserAccount extends VersionedEntity {
    @Column(nullable = false, length = 254)
    public String email;
    @Column(nullable = false, length = 100)
    public String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    public Role role;
    public boolean enabled;
    public boolean mustChangePassword;
    public long tokenVersion;
    @OneToOne(fetch = FetchType.LAZY)
    public Employee employee;
}
