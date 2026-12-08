package com.portfolio.ems.audit;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface AuditRepository extends JpaRepository<AuditLog, Long> {
    @Query("""
           select a from AuditLog a where (:entityType is null or a.entityType = :entityType)
           and (:action is null or a.action = :action)
           """)
    Page<AuditLog> search(String entityType, String action, Pageable page);
}
