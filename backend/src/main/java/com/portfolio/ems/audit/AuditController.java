package com.portfolio.ems.audit;

import com.portfolio.ems.common.Paging.Envelope;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditController {
    private final AuditSearch audit;

    public AuditController(AuditSearch audit) {
        this.audit = audit;
    }

    public record View(long id, Long actorUserId, String action, String entityType, Long entityId,
                       String summary, String requestId, Instant createdAt) {}

    @GetMapping
    Envelope<View> list(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
                        @RequestParam(required = false) @Pattern(regexp = "[A-Z_]{1,50}") String entityType,
                        @RequestParam(required = false) @Pattern(regexp = "[A-Z_]{1,50}") String action) {
        return audit.list(page, size, entityType, action);
    }
}
