package com.repark.service;

import com.repark.api.ApiDtos.FreeInterval;
import com.repark.model.Reservation;
import java.time.Instant;
import java.util.*;

/** Subtracts booked half-open intervals from a published availability window. */
public final class IntervalMath {
    private IntervalMath() {}
    public static List<FreeInterval> subtract(UUID availabilityId,Instant from,Instant to,List<Reservation> bookings) {
        if(!to.isAfter(from)) return List.of();
        var sorted=bookings.stream().filter(b -> b.status==Reservation.Status.ACTIVE)
                .sorted(Comparator.comparing(b -> b.startsAt)).toList();
        List<FreeInterval> free=new ArrayList<>(); Instant cursor=from;
        for(Reservation booking:sorted) {
            if(!booking.endsAt.isAfter(cursor)) continue;
            if(!booking.startsAt.isBefore(to)) break;
            if(booking.startsAt.isAfter(cursor)) free.add(new FreeInterval(availabilityId,cursor,
                booking.startsAt.isBefore(to)?booking.startsAt:to));
            if(booking.endsAt.isAfter(cursor)) cursor=booking.endsAt;
            if(!cursor.isBefore(to)) break;
        }
        if(cursor.isBefore(to)) free.add(new FreeInterval(availabilityId,cursor,to));
        return free;
    }
}
