package com.portfolio.ems.audit;

import com.portfolio.ems.common.Paging;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;

@Service
public class AuditSearch {
    private final AuditRepository repository;

    public AuditSearch(AuditRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Paging.Envelope<AuditController.View> list(int page, int size, String entityType, String action) {
        return Paging.map(repository.search(entityType, action, Paging.request(page, size, "createdAt,desc", Set.of("createdAt"))),
                event -> new AuditController.View(event.id, event.actorUserId, event.action, event.entityType, event.entityId,
                        event.summary, event.requestId, event.createdAt));
    }
}
