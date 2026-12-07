package com.repark.service;

import com.repark.api.ApiDtos.*;
import com.repark.model.*;
import com.repark.repo.*;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
public class ParkingService {
    private final SpotRepository spots;
    private final AvailabilityRepository availability;
    private final ReservationRepository reservations;
    private final ResidentRepository residents;
    private final AuditService audit;
    private final ParkingEvents events;
    public ParkingService(SpotRepository spots,AvailabilityRepository availability,ReservationRepository reservations,
                          ResidentRepository residents,AuditService audit,ParkingEvents events) {
        this.spots=spots; this.availability=availability; this.reservations=reservations;
        this.residents=residents; this.audit=audit; this.events=events;
    }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT,message); }
    private ParkingSpot findSpot(UUID id) { return spots.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Parking spot not found.")); }
    private boolean owns(ParkingSpot spot, UUID id) {
        return spot != null && spot.owner != null && Objects.equals(spot.owner.getId(), id);
    }
    private boolean admin(Resident actor) { return actor.role==Resident.Role.ADMIN; }

    @Transactional
    public List<SpotView> browse(UUID visitorId) {
        Instant from=Instant.now(); Instant to=from.plus(Duration.ofDays(60));
        List<SpotView> result=new ArrayList<>();
        for(ParkingSpot spot:spots.findByActiveTrueOrderByLabelAsc()) {
            List<FreeInterval> intervals=new ArrayList<>();
            for(AvailabilityWindow window:availability.forSpotBetween(spot.id,from,to)) {
                Instant start=window.startsAt.isAfter(from)?window.startsAt:from;
                Instant end=window.endsAt.isBefore(to)?window.endsAt:to;
                for(FreeInterval interval:IntervalMath.subtract(window.id,start,end,
                    reservations.activeForWindow(window.id,start,Reservation.Status.ACTIVE))) {
                    Instant roundedStart=interval.startsAt().truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
                    if(roundedStart.isBefore(interval.startsAt())) roundedStart=roundedStart.plusSeconds(60);
                    Instant roundedEnd=interval.endsAt().truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
                    if(Duration.between(roundedStart,roundedEnd).compareTo(Duration.ofMinutes(15))>=0)
                        intervals.add(new FreeInterval(window.id,roundedStart,roundedEnd));
                }
            }
            result.add(new SpotView(spot.id,spot.label,spot.level,
                spot.owner==null?"Unassigned":spot.owner.getFullName(),owns(spot,visitorId),intervals));
        }
        return result;
    }
    @Transactional
    public List<AvailabilityView> myWindows(UUID id) {
        Instant now=Instant.now();
        return availability.futureByOwner(id,now).stream().map(w -> new AvailabilityView(w.id,w.spot.id,
            w.spot.label,w.startsAt,w.endsAt,reservations.countFutureForWindow(w.id,now,Reservation.Status.ACTIVE))).toList();
    }
    @Transactional
    public List<AdminSpot> adminSpots() { return spots.findAllByOrderByLabelAsc().stream().map(this::asAdmin).toList(); }
    private AdminSpot asAdmin(ParkingSpot s) {
        return new AdminSpot(s.id,s.label,s.level,s.owner==null?null:s.owner.getId(),
            s.owner==null?"Unassigned":s.owner.getFullName(),s.active);
    }
    @Transactional
    public AvailabilityView publish(UUID ownerId,AvailabilityInput input) {
        Instant now=Instant.now();
        if(input.startsAt()==null || input.endsAt()==null || input.startsAt().isBefore(now.minusSeconds(30)) ||
           !input.endsAt().isAfter(input.startsAt()) || input.startsAt().isAfter(now.plus(Duration.ofDays(90))) ||
           Duration.between(input.startsAt(),input.endsAt()).compareTo(Duration.ofMinutes(15))<0 ||
           Duration.between(input.startsAt(),input.endsAt()).compareTo(Duration.ofDays(30))>0)
            throw bad("Choose a future period between 15 minutes and 30 days (within the next 90 days).");
        ParkingSpot spot=spots.lockById(input.spotId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Parking spot not found."));
        if(!spot.active || !owns(spot,ownerId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the assigned owner may share this spot.");
        if(!availability.forSpotBetween(spot.id,input.startsAt(),input.endsAt()).isEmpty())
            throw conflict("You already shared this spot during those times.");
        AvailabilityWindow w=new AvailabilityWindow(); w.spot=spot; w.startsAt=input.startsAt(); w.endsAt=input.endsAt();
        availability.save(w); audit.log(residents.getReferenceById(ownerId),"AVAILABILITY_PUBLISHED",w.id); events.changedAfterCommit();
        return new AvailabilityView(w.id,spot.id,spot.label,w.startsAt,w.endsAt,0);
    }
    @Transactional
    public void unpublish(UUID id,Resident actor) {
        AvailabilityWindow w=availability.lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Availability not found."));
        if(!owns(w.spot,actor.id) && !admin(actor)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not your parking spot.");
        if(!w.active) return;
        if(reservations.countFutureForWindow(w.id,Instant.now(),Reservation.Status.ACTIVE)>0)
            throw conflict("This time has active reservations. Ask visitors to cancel before removing it.");
        w.active=false; availability.save(w); audit.log(actor,"AVAILABILITY_REMOVED",id); events.changedAfterCommit();
    }
    @Transactional
    public BookingView reserve(UUID residentId,ReserveInput input) {
        Instant now=Instant.now();
        UUID spotId=availability.spotIdOf(input.availabilityId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND,"Availability not found."));
        spots.lockById(spotId).orElseThrow(() -> conflict("Space no longer exists."));
        AvailabilityWindow w=availability.lockById(input.availabilityId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND,"Availability not found."));
        if(!w.active || !w.spot.active) throw conflict("This parking spot is no longer available.");
        if(owns(w.spot,residentId)) throw bad("You don't need to reserve your own parking spot.");
        Duration duration=Duration.between(input.startsAt(),input.endsAt());
        if(input.startsAt().isBefore(now.minusSeconds(30)) || duration.compareTo(Duration.ofMinutes(15))<0 ||
           duration.compareTo(Duration.ofHours(24))>0 || input.startsAt().isBefore(w.startsAt) ||
           input.endsAt().isAfter(w.endsAt)) throw bad("Select 15 minutes to 24 hours entirely within the available period.");
        // Row lock serializes competing requests; PostgreSQL EXCLUDE constraint is defense in depth.
        boolean overlaps=reservations.activeForWindow(w.id,input.startsAt(),Reservation.Status.ACTIVE).stream()
            .anyMatch(r -> r.startsAt.isBefore(input.endsAt()) && r.endsAt.isAfter(input.startsAt()));
        if(overlaps) throw conflict("That time has just been reserved. Please pick another.");
        Reservation r=new Reservation(); r.availability=w; r.spot=w.spot; r.startsAt=input.startsAt(); r.endsAt=input.endsAt();
        r.bookedBy=residents.getReferenceById(residentId); reservations.save(r);
        audit.log(r.bookedBy,"RESERVATION_CREATED",r.id); events.changedAfterCommit();
        return bookingView(r);
    }
    @Transactional
    public List<BookingView> myBookings(UUID id) {
        return reservations.upcomingForUser(id,Instant.now()).stream().map(this::bookingView).toList();
    }
    private BookingView bookingView(Reservation r) {
        return new BookingView(r.id,r.spot.id,r.spot.label,r.spot.level,r.startsAt,r.endsAt,r.status.name());
    }
    @Transactional
    public void cancelBooking(UUID id,Resident actor) {
        Reservation r=reservations.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Reservation not found."));
        if(!Objects.equals(r.bookedBy == null ? null : r.bookedBy.getId(), actor.id) && !admin(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not your reservation.");
        if(r.status==Reservation.Status.CANCELLED) return;
        if(!r.endsAt.isAfter(Instant.now())) throw bad("Past reservations cannot be cancelled.");
        r.status=Reservation.Status.CANCELLED; reservations.save(r); audit.log(actor,"RESERVATION_CANCELLED",id); events.changedAfterCommit();
    }
    @Transactional
    public AdminSpot createSpot(Resident actor,SpotInput data) {
        String label=data.label().strip().toUpperCase(Locale.ROOT);
        if(spots.existsByLabelIgnoreCase(label)) throw conflict("This spot label already exists.");
        ParkingSpot spot=new ParkingSpot(); spot.label=label; spot.level=data.level().strip();
        spot.owner=owner(data.ownerId()); spots.save(spot);
        audit.log(actor,"SPOT_CREATED",spot.id); events.changedAfterCommit(); return asAdmin(spot);
    }
    @Transactional
    public AdminSpot updateSpot(UUID id,Resident actor,SpotInput data) {
        ParkingSpot spot=spots.lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Parking spot not found.")); if(!spot.active) throw bad("Archived parking spots cannot be edited.");
        String label=data.label().strip().toUpperCase(Locale.ROOT);
        if(!spot.label.equalsIgnoreCase(label) && spots.existsByLabelIgnoreCase(label)) throw conflict("This spot label already exists.");
        UUID oldOwner=spot.owner==null?null:spot.owner.getId();
        if(!Objects.equals(oldOwner,data.ownerId()) && !availability.futureBySpot(id,Instant.now()).isEmpty())
            throw conflict("Remove future availability before changing the owner. Existing bookings must be cancelled first.");
        spot.label=label; spot.level=data.level().strip(); spot.owner=owner(data.ownerId());
        spots.save(spot); audit.log(actor,"SPOT_UPDATED",id); events.changedAfterCommit(); return asAdmin(spot);
    }
    @Transactional
    public void archiveSpot(UUID id,Resident actor) {
        ParkingSpot spot=spots.lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Parking spot not found."));
        if(reservations.countFutureForSpot(id,Instant.now(),Reservation.Status.ACTIVE)>0)
            throw conflict("This spot has active reservations. They must be cancelled first.");
        // Archive without deleting history or breaking foreign keys.
        spot.active=false; spots.save(spot); audit.log(actor,"SPOT_ARCHIVED",id); events.changedAfterCommit();
    }
    private Resident owner(UUID id) {
        if(id==null) return null;
        Resident r=residents.findById(id).orElseThrow(() -> bad("Owner not found."));
        if(r.role!=Resident.Role.RESIDENT) throw bad("Select a resident as the owner.");
        return r;
    }
    @Transactional
    public Overview overview() {
        var active=spots.findByActiveTrueOrderByLabelAsc(); Instant now=Instant.now();
        return new Overview(active.size(),active.stream().filter(s->s.owner!=null).count(),
            residents.findByRoleOrderByFullNameAsc(Resident.Role.RESIDENT).size(),
            reservations.countUpcoming(now,Reservation.Status.ACTIVE),availability.countFuture(now));
    }
}
