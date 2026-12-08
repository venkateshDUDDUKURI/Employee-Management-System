package com.portfolio.ems.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    public UserAccount user;
    @Column(nullable = false, columnDefinition = "char(64)")
    public String tokenHash;
    @Column(nullable = false, length = 36)
    public String familyId;
    public Instant expiresAt;
    public Instant createdAt;
    public Instant revokedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    public RefreshToken replacedBy;
}
