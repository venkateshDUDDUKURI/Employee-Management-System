package com.portfolio.ems.common;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;

@MappedSuperclass
public abstract class VersionedEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Version
    public long version;
    @CreationTimestamp
    public Instant createdAt;
    @UpdateTimestamp
    public Instant updatedAt;

    public void requireVersion(long expected) {
        if (version != expected) throw ApiException.conflict("STALE_VERSION", "This record changed. Reload it and try again.");
    }
}
