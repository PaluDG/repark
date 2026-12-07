package com.repark.service;

import com.repark.api.ApiDtos.AvailabilityInput;
import com.repark.model.ParkingSpot;
import com.repark.model.Reservation;
import com.repark.model.Resident;
import com.repark.repo.AvailabilityRepository;
import com.repark.repo.ReservationRepository;
import com.repark.repo.ResidentRepository;
import com.repark.repo.SpotRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

class ParkingServiceOwnershipTest {
    private final SpotRepository spots = mock(SpotRepository.class);
    private final AvailabilityRepository availability = mock(AvailabilityRepository.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final ResidentRepository residents = mock(ResidentRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final ParkingEvents events = mock(ParkingEvents.class);
    private final ParkingService parking = new ParkingService(spots, availability, reservations, residents, audit, events);

    /**
     * Simulates a Hibernate lazy proxy: direct public field reads are null, but
     * proxied getters correctly return the owner identifier and name.
     */
    private static Resident proxyLikeOwner(UUID ownerId, String name) {
        return new Resident() {
            @Override public UUID getId() { return ownerId; }
            @Override public String getFullName() { return name; }
        };
    }

    @Test
    void residentCanBrowseSpotsWithUnassignedAndLazyOwners() {
        UUID residentId = UUID.randomUUID();
        ParkingSpot assigned = new ParkingSpot();
        assigned.id = UUID.randomUUID();
        assigned.label = "A-01";
        assigned.owner = proxyLikeOwner(residentId, "Resident One");
        ParkingSpot unassigned = new ParkingSpot();
        unassigned.id = UUID.randomUUID();
        unassigned.label = "A-02";

        when(spots.findByActiveTrueOrderByLabelAsc()).thenReturn(List.of(assigned, unassigned));
        when(availability.forSpotBetween(any(), any(), any())).thenReturn(List.of());

        var result = parking.browse(residentId);
        assertThat(result).hasSize(2);
        assertThat(result.get(0).mine()).isTrue();
        assertThat(result.get(0).ownerName()).isEqualTo("Resident One");
        assertThat(result.get(1).mine()).isFalse();
        assertThat(result.get(1).ownerName()).isEqualTo("Unassigned");
    }

    @Test
    void administratorCanReadOwnershipWithoutTouchingProxyFields() {
        UUID residentId = UUID.randomUUID();
        ParkingSpot assigned = new ParkingSpot();
        assigned.id = UUID.randomUUID();
        assigned.label = "A-01";
        assigned.owner = proxyLikeOwner(residentId, "Resident One");
        when(spots.findAllByOrderByLabelAsc()).thenReturn(List.of(assigned));

        var result = parking.adminSpots();
        assertThat(result).hasSize(1);
        assertThat(result.get(0).ownerId()).isEqualTo(residentId);
        assertThat(result.get(0).ownerName()).isEqualTo("Resident One");
    }

    @Test
    void ownerCanPublishAvailabilityWhenOwnerIsLazy() {
        UUID residentId = UUID.randomUUID();
        ParkingSpot spot = new ParkingSpot();
        spot.id = UUID.randomUUID();
        spot.label = "A-01";
        spot.owner = proxyLikeOwner(residentId, "Resident One");
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        AvailabilityInput input = new AvailabilityInput(spot.id, start, start.plus(1, ChronoUnit.HOURS));

        when(spots.lockById(spot.id)).thenReturn(Optional.of(spot));
        when(availability.forSpotBetween(spot.id, input.startsAt(), input.endsAt())).thenReturn(List.of());
        when(residents.getReferenceById(residentId)).thenReturn(spot.owner);

        assertThatCode(() -> parking.publish(residentId, input)).doesNotThrowAnyException();
        verify(events).changedAfterCommit();
    }

    @Test
    void bookingOwnerCanCancelWhenBookedByIsLazy() {
        UUID residentId = UUID.randomUUID();
        Reservation reservation = new Reservation();
        reservation.id = UUID.randomUUID();
        reservation.bookedBy = proxyLikeOwner(residentId, "Resident One");
        reservation.endsAt = Instant.now().plus(1, ChronoUnit.DAYS);
        Resident actor = new Resident();
        actor.id = residentId;

        when(reservations.findById(reservation.id)).thenReturn(Optional.of(reservation));
        parking.cancelBooking(reservation.id, actor);

        assertThat(reservation.status).isEqualTo(Reservation.Status.CANCELLED);
        verify(events).changedAfterCommit();
    }
}
