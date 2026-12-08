package com.portfolio.ems.department;

import com.portfolio.ems.common.VersionedEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "departments")
public class Department extends VersionedEntity {
    @Column(nullable = false, length = 100)
    public String name;
    @Column(length = 500)
    public String description;
}
