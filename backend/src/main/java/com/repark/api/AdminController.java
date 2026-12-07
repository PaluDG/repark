package com.repark.api;

import com.repark.api.ApiDtos.*;
import com.repark.security.SessionUser;
import com.repark.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequestMapping("/api/admin")
public class AdminController {
    private final ParkingService parking; private final AuthService auth;
    public AdminController(ParkingService parking,AuthService auth) { this.parking=parking; this.auth=auth; }
    @GetMapping("/overview") public Overview overview() { return parking.overview(); }
    @GetMapping("/residents") public List<ResidentBrief> residents() { return auth.residentList(); }
    @GetMapping("/spots") public List<AdminSpot> spots() { return parking.adminSpots(); }
    @PostMapping("/spots") @ResponseStatus(HttpStatus.CREATED)
    public AdminSpot create(@AuthenticationPrincipal SessionUser user,@Valid @RequestBody SpotInput input) {
        return parking.createSpot(auth.require(user.id()),input);
    }
    @PutMapping("/spots/{id}") public AdminSpot update(@PathVariable UUID id,@AuthenticationPrincipal SessionUser user,
                                                        @Valid @RequestBody SpotInput input) {
        return parking.updateSpot(id,auth.require(user.id()),input);
    }
    @DeleteMapping("/spots/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID id,@AuthenticationPrincipal SessionUser user) {
        parking.archiveSpot(id,auth.require(user.id()));
    }
    @PostMapping("/invitations") @ResponseStatus(HttpStatus.CREATED)
    public InviteView invite(@AuthenticationPrincipal SessionUser user) { return auth.makeInvite(auth.require(user.id())); }
}
