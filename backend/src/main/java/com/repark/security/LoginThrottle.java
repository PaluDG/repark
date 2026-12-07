package com.repark.security;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Single-instance safeguard. Use Redis/shared rate limiting behind a load balancer. */
@Component
public class LoginThrottle {
    private record Entry(int failures,Instant firstFailure) {}
    private final ConcurrentHashMap<String,Entry> attempts = new ConcurrentHashMap<>();
    public void check(String key) {
        Entry e=attempts.get(key);
        if(e!=null && Instant.now().isBefore(e.firstFailure.plusSeconds(15*60)) && e.failures>=6)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts. Try again in 15 minutes.");
    }
    public void fail(String key) {
        attempts.compute(key,(k,e) -> e==null || Instant.now().isAfter(e.firstFailure.plusSeconds(15*60))
            ? new Entry(1,Instant.now()) : new Entry(e.failures+1,e.firstFailure));
        if(attempts.size()>10000) attempts.entrySet().removeIf(e -> Instant.now().isAfter(e.getValue().firstFailure.plusSeconds(900)));
    }
    public void success(String key) { attempts.remove(key); }
}
