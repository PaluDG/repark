package com.repark.service;
import com.repark.model.*;
import com.repark.repo.AuditRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
@Service
public class AuditService {
    private final AuditRepository events;
    public AuditService(AuditRepository events) { this.events=events; }
    public void log(Resident actor,String action,UUID subject) {
        AuditEvent event=new AuditEvent(); event.actor=actor; event.eventType=action; event.subjectId=subject;
        events.save(event);
    }
}
