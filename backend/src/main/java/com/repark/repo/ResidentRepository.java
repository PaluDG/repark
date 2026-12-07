package com.repark.repo;
import com.repark.model.Resident;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ResidentRepository extends JpaRepository<Resident,UUID> {
    Optional<Resident> findByEmailLookup(String lookup);
    List<Resident> findByRoleOrderByFullNameAsc(Resident.Role role);
}
