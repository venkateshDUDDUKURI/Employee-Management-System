package com.portfolio.ems.audit;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public Long actorUserId;
    public String action;
    public String entityType;
    public Long entityId;
    public String summary;
    public String requestId;
    public Instant createdAt;
}
