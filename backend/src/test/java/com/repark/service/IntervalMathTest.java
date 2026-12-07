package com.repark.service;
import com.repark.model.Reservation;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
class IntervalMathTest {
    @Test void splitsOpenWindowAroundExistingBooking() {
        Instant start=Instant.parse("2027-01-01T10:00:00Z");
        Reservation r=new Reservation(); r.startsAt=start.plusSeconds(3600);
        r.endsAt=start.plusSeconds(7200);
        var result=IntervalMath.subtract(UUID.randomUUID(),start,start.plusSeconds(10800),List.of(r));
        assertThat(result).hasSize(2);
        assertThat(result.get(0).endsAt()).isEqualTo(r.startsAt);
        assertThat(result.get(1).startsAt()).isEqualTo(r.endsAt);
    }
    @Test void excludesCancelledReservations() {
        Instant start=Instant.parse("2027-01-01T10:00:00Z");
        Reservation r=new Reservation(); r.startsAt=start; r.endsAt=start.plusSeconds(1800);
        r.status=Reservation.Status.CANCELLED;
        assertThat(IntervalMath.subtract(UUID.randomUUID(),start,start.plusSeconds(3600),List.of(r))).hasSize(1);
    }
}
