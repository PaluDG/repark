package com.repark.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="audit_events")
public class AuditEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="actor_id") public Resident actor;
    @Column(name="event_type",nullable=false,length=60) public String eventType;
    @Column(name="subject_id") public UUID subjectId;
    @Column(name="occurred_at",nullable=false) public Instant occurredAt = Instant.now();
}
