package com.repark.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="reservations")
public class Reservation {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="availability_id") public AvailabilityWindow availability;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="spot_id") public ParkingSpot spot;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="booked_by_id") public Resident bookedBy;
    @Column(name="starts_at",nullable=false) public Instant startsAt;
    @Column(name="ends_at",nullable=false) public Instant endsAt;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=12) public Status status = Status.ACTIVE;
    @Column(name="created_at",nullable=false) public Instant createdAt = Instant.now();
    public enum Status { ACTIVE, CANCELLED }
}
