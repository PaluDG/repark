package com.repark.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="residents")
public class Resident {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @Column(name="full_name",nullable=false,length=100) public String fullName;
    @Column(name="email_ciphertext",nullable=false,columnDefinition="text") public String emailCiphertext;
    @Column(name="email_lookup",nullable=false,length=64,unique=true) public String emailLookup;
    @Column(name="password_hash",nullable=false) public String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=12) public Role role = Role.RESIDENT;
    @Column(name="created_at",nullable=false) public Instant createdAt = Instant.now();
    // Use accessors for Hibernate lazy proxies. Reading public fields on an uninitialized
    // proxy may return null even when the underlying row has a non-null identifier.
    public UUID getId() { return id; }
    public String getFullName() { return fullName; }
    public enum Role { RESIDENT, ADMIN }
}
