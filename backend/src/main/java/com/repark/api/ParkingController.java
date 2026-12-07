package com.repark.api;

import com.repark.api.ApiDtos.*;
import com.repark.security.SessionUser;
import com.repark.service.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api")
public class ParkingController {
    private final ParkingService parking;
    private final AuthService auth;
    public ParkingController(ParkingService parking,AuthService auth) { this.parking=parking; this.auth=auth; }
    @GetMapping("/spots") public List<SpotView> spots(@AuthenticationPrincipal SessionUser user) { return parking.browse(user.id()); }
    @GetMapping("/availability/mine") public List<AvailabilityView> mine(@AuthenticationPrincipal SessionUser user) { return parking.myWindows(user.id()); }
    @PostMapping("/availability") @ResponseStatus(HttpStatus.CREATED)
    public AvailabilityView publish(@AuthenticationPrincipal SessionUser user,@Valid @RequestBody AvailabilityInput input) {
        return parking.publish(user.id(),input);
    }
    @DeleteMapping("/availability/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unpublish(@PathVariable UUID id,@AuthenticationPrincipal SessionUser user) {
        parking.unpublish(id,auth.require(user.id()));
    }
    @GetMapping("/reservations/mine") public List<BookingView> myBookings(@AuthenticationPrincipal SessionUser user) {
        return parking.myBookings(user.id());
    }
    @PostMapping("/reservations") @ResponseStatus(HttpStatus.CREATED)
    public BookingView reserve(@AuthenticationPrincipal SessionUser user,@Valid @RequestBody ReserveInput input) {
        return parking.reserve(user.id(),input);
    }
    @DeleteMapping("/reservations/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable UUID id,@AuthenticationPrincipal SessionUser user) {
        parking.cancelBooking(id,auth.require(user.id()));
    }
}
