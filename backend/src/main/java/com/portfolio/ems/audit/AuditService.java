package com.portfolio.ems.audit;

import com.portfolio.ems.common.RequestContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service
public class AuditService {
    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void record(Long actor, String action, String type, Long entity, String summary) {
        var event = new AuditLog();
        event.actorUserId = actor;
        event.action = action;
        event.entityType = type;
        event.entityId = entity;
        event.summary = summary;
        event.requestId = RequestContext.id();
        event.createdAt = Instant.now();
        repository.save(event);
    }
}
