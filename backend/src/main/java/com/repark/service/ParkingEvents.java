package com.repark.service;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Sends only a generic change signal. Private parking details are still obtained
 * from the existing authenticated REST endpoints; no resident data is broadcast.
 */
@Component
public class ParkingEvents {
    private static final int MAX_CONNECTIONS_PER_RESIDENT = 8;
    private final ConcurrentMap<UUID, Set<SseEmitter>> clients = new ConcurrentHashMap<>();

    public SseEmitter subscribe(UUID residentId) {
        Set<SseEmitter> connections = clients.computeIfAbsent(residentId, key -> ConcurrentHashMap.newKeySet());
        if (connections.size() >= MAX_CONNECTIONS_PER_RESIDENT)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many live connections.");
        // The reverse proxy is kept alive with comments; no database transactions stay open.
        SseEmitter emitter = new SseEmitter(0L);
        connections.add(emitter);
        Runnable cleanup = () -> {
            connections.remove(emitter);
            if (connections.isEmpty()) clients.remove(residentId, connections);
        };
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        try {
            emitter.send(SseEmitter.event().name("connected").data("ready"));
        } catch (IOException | IllegalStateException error) {
            cleanup.run();
            emitter.completeWithError(error);
        }
        return emitter;
    }

    /** Announce changes only after the associated write commits successfully. */
    public void changedAfterCommit() {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { sendChange(); }
            });
        } else {
            // Also supports non-transactional callers and lightweight unit tests.
            sendChange();
        }
    }

    private void sendChange() {
        broadcast(SseEmitter.event().name("parking-changed").data("changed"));
    }

    @Scheduled(fixedDelay = 20_000)
    public void keepAlive() {
        broadcast(SseEmitter.event().comment("keep-alive"));
    }

    private void broadcast(SseEmitter.SseEventBuilder message) {
        // Small, private buildings: bounded per-account listeners; no polling on the server.
        clients.values().forEach(connections -> connections.forEach(emitter -> {
            try {
                emitter.send(message);
            } catch (IOException | IllegalStateException error) {
                // MVC will clean up the failed emitter; remove it eagerly as well.
                connections.remove(emitter);
                emitter.complete();
            }
        }));
    }
}
