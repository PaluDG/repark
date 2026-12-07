package com.repark.repo;
import com.repark.model.Reservation;
import com.repark.model.Reservation.Status;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface ReservationRepository extends JpaRepository<Reservation,UUID> {
    @Query("select r from Reservation r where r.availability.id = :windowId and r.status = :status and r.endsAt > :from order by r.startsAt")
    List<Reservation> activeForWindow(@Param("windowId") UUID windowId,@Param("from") Instant from,@Param("status") Status status);
    @Query("select count(r) from Reservation r where r.availability.id = :windowId and r.status = :status and r.endsAt > :now")
    long countFutureForWindow(@Param("windowId") UUID windowId,@Param("now") Instant now,@Param("status") Status status);
    @Query("select count(r) from Reservation r where r.spot.id = :spotId and r.status = :status and r.endsAt > :now")
    long countFutureForSpot(@Param("spotId") UUID spotId,@Param("now") Instant now,@Param("status") Status status);
    @Query("select r from Reservation r join fetch r.spot where r.bookedBy.id = :userId and r.endsAt > :now order by r.startsAt")
    List<Reservation> upcomingForUser(@Param("userId") UUID userId,@Param("now") Instant now);
    @Query("select count(r) from Reservation r where r.status = :status and r.endsAt > :now")
    long countUpcoming(@Param("now") Instant now,@Param("status") Status status);
}
