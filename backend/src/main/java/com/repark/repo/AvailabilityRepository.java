package com.repark.repo;
import com.repark.model.AvailabilityWindow;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AvailabilityRepository extends JpaRepository<AvailabilityWindow,UUID> {
    @Query("select w from AvailabilityWindow w where w.active = true and w.spot.id = :spotId and w.endsAt > :from and w.startsAt < :to order by w.startsAt")
    List<AvailabilityWindow> forSpotBetween(@Param("spotId") UUID spotId,@Param("from") Instant from,@Param("to") Instant to);
    @Query("select w from AvailabilityWindow w where w.active = true and w.spot.id = :spotId and w.endsAt > :now order by w.startsAt")
    List<AvailabilityWindow> futureBySpot(@Param("spotId") UUID spotId,@Param("now") Instant now);
    @Query("select w.spot.id from AvailabilityWindow w where w.id = :id")
    Optional<UUID> spotIdOf(@Param("id") UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from AvailabilityWindow w join fetch w.spot s left join fetch s.owner where w.id = :id")
    Optional<AvailabilityWindow> lockById(@Param("id") UUID id);
    @Query("select w from AvailabilityWindow w join fetch w.spot s where w.active = true and s.active = true and s.owner.id = :ownerId and w.endsAt > :now order by w.startsAt")
    List<AvailabilityWindow> futureByOwner(@Param("ownerId") UUID ownerId,@Param("now") Instant now);
    @Query("select count(w) from AvailabilityWindow w where w.active = true and w.endsAt > :now and w.spot.active = true")
    long countFuture(@Param("now") Instant now);
}
