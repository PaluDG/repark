package com.repark.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="availability_windows")
public class AvailabilityWindow {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="spot_id") public ParkingSpot spot;
    @Column(name="starts_at",nullable=false) public Instant startsAt;
    @Column(name="ends_at",nullable=false) public Instant endsAt;
    @Column(nullable=false) public boolean active = true;
    @Column(name="created_at",nullable=false) public Instant createdAt = Instant.now();
}
