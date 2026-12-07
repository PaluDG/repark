package com.repark.repo;
import com.repark.model.ParkingSpot;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
public interface SpotRepository extends JpaRepository<ParkingSpot,UUID> {
    @EntityGraph(attributePaths = "owner")
    List<ParkingSpot> findByActiveTrueOrderByLabelAsc();
    List<ParkingSpot> findByOwnerIdAndActiveTrueOrderByLabelAsc(UUID ownerId);
    @EntityGraph(attributePaths = "owner")
    List<ParkingSpot> findAllByOrderByLabelAsc();
    boolean existsByLabelIgnoreCase(String label);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ParkingSpot s where s.id = :id")
    Optional<ParkingSpot> lockById(@org.springframework.data.repository.query.Param("id") UUID id);
}
