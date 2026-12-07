package com.repark.api;

import com.repark.security.SessionUser;
import com.repark.service.ParkingEvents;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Same-origin, session-authenticated server-sent events for all residents. */
@RestController
public class LiveEventsController {
    private final ParkingEvents events;
    public LiveEventsController(ParkingEvents events) { this.events = events; }

    @GetMapping(path = "/api/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> subscribe(@AuthenticationPrincipal SessionUser user) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header("X-Accel-Buffering", "no")
            .body(events.subscribe(user.id()));
    }
}
