package com.repark.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="parking_spots")
public class ParkingSpot {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @Column(nullable=false,length=24,unique=true) public String label;
    @Column(nullable=false,length=40) public String level = "Ground level";
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="owner_id") public Resident owner;
    @Column(nullable=false) public boolean active = true;
    @Column(name="created_at",nullable=false) public Instant createdAt = Instant.now();
}
