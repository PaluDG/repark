package com.repark.api;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;

public final class ApiDtos {
    private ApiDtos() {}
    public record Login(@NotBlank @Email String email,@NotBlank String password) {}
    public record Register(@NotBlank @Size(max=100) String name,@Email @NotBlank String email,
                           @NotBlank String password,@NotBlank String inviteCode) {}
    public record Profile(UUID id,String name,String email,String role) {}
    public record ResidentBrief(UUID id,String name,String email) {}
    public record FreeInterval(UUID availabilityId,Instant startsAt,Instant endsAt) {}
    public record SpotView(UUID id,String label,String level,String ownerName,boolean mine,
                           List<FreeInterval> freeIntervals) {}
    public record AvailabilityInput(@NotNull UUID spotId,@NotNull Instant startsAt,@NotNull Instant endsAt) {}
    public record AvailabilityView(UUID id,UUID spotId,String label,Instant startsAt,Instant endsAt,long reservations) {}
    public record ReserveInput(@NotNull UUID availabilityId,@NotNull Instant startsAt,@NotNull Instant endsAt) {}
    public record BookingView(UUID id,UUID spotId,String label,String level,Instant startsAt,Instant endsAt,String status) {}
    public record SpotInput(@NotBlank @Size(max=24) String label,@NotBlank @Size(max=40) String level,UUID ownerId) {}
    public record AdminSpot(UUID id,String label,String level,UUID ownerId,String ownerName,boolean active) {}
    public record Overview(long spots,long assigned,long residents,long upcomingBookings,long openWindows) {}
    public record InviteView(String code,Instant expiresAt) {}
    public record ErrorBody(String message) {}
}
