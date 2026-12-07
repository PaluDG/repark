package com.repark.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="invitations")
public class Invitation {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @Column(name="code_lookup",nullable=false,length=64,unique=true) public String codeLookup;
    @Column(name="created_at",nullable=false) public Instant createdAt = Instant.now();
    @Column(name="expires_at",nullable=false) public Instant expiresAt;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="used_by") public Resident usedBy;
}
