package com.repark.repo;
import com.repark.model.Invitation;
import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface InvitationRepository extends JpaRepository<Invitation,UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invitation i where i.codeLookup = :lookup")
    Optional<Invitation> lockByLookup(@Param("lookup") String lookup);
}
