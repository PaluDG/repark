package com.repark.service;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class ParkingEventsTest {
    @Test void connectsAndSendsHeartbeatWithoutLoggedInUserData() {
        ParkingEvents events = new ParkingEvents();
        var emitter = events.subscribe(UUID.randomUUID());
        assertThat(emitter).isNotNull();
        assertThatCode(() -> {
            events.keepAlive();
            events.changedAfterCommit();
        }).doesNotThrowAnyException();
        emitter.complete();
    }
    @Test void queuesChangesUntilTransactionCommit() {
        ParkingEvents events = new ParkingEvents();
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            events.changedAfterCommit();
            assertThat(TransactionSynchronizationManager.getSynchronizations()).hasSize(1);
            assertThatCode(() -> TransactionSynchronizationManager.getSynchronizations()
                .forEach(callback -> callback.afterCommit())).doesNotThrowAnyException();
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }
}
