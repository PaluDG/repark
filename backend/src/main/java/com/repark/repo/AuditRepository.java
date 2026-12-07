package com.repark.repo;
import com.repark.model.AuditEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AuditRepository extends JpaRepository<AuditEvent,UUID> {}
