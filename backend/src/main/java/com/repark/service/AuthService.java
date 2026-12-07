package com.repark.service;

import com.repark.api.ApiDtos.*;
import com.repark.model.*;
import com.repark.repo.*;
import com.repark.security.*;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
public class AuthService {
    private final ResidentRepository residents;
    private final InvitationRepository invitations;
    private final EmailCrypto crypto;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final ParkingEvents events;
    private final SecureRandom random=new SecureRandom();
    public AuthService(ResidentRepository residents,InvitationRepository invitations,EmailCrypto crypto,
                       PasswordEncoder passwords,AuditService audit,ParkingEvents events) {
        this.residents=residents; this.invitations=invitations; this.crypto=crypto; this.passwords=passwords; this.audit=audit; this.events=events;
    }
    public Resident authenticate(String email,String password) {
        Optional<Resident> resident=residents.findByEmailLookup(crypto.lookup(email));
        // Always exercise password comparison, even for unknown email.
        String dummy="$2a$12$UqJx75EvDvfKeJ2/NSRFu..Ovln20xIcKkNH.MUE6oCU5QV8s.GnO";
        if(resident.isEmpty()) { passwords.matches(password,dummy); throw invalidLogin(); }
        if(!passwords.matches(password,resident.get().passwordHash)) throw invalidLogin();
        return resident.get();
    }
    private ResponseStatusException invalidLogin() { return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Incorrect email or password."); }
    public Profile profile(Resident r) { return new Profile(r.id,r.fullName,crypto.decrypt(r.emailCiphertext),r.role.name()); }
    @Transactional
    public Profile register(Register input) {
        verifyPassword(input.password());
        String code=input.inviteCode().strip();
        Invitation invite=invitations.lockByLookup(crypto.lookup(code)).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.BAD_REQUEST,"That invitation is invalid or expired."));
        if(invite.usedBy!=null || !invite.expiresAt.isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"That invitation is invalid or expired.");
        String lookup=crypto.lookup(input.email());
        if(residents.findByEmailLookup(lookup).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"An account already uses this email.");
        Resident resident=new Resident(); resident.fullName=input.name().strip();
        if(resident.fullName.length()<2) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter your full name.");
        resident.emailLookup=lookup; resident.emailCiphertext=crypto.encrypt(input.email());
        resident.passwordHash=passwords.encode(input.password()); resident.role=Resident.Role.RESIDENT;
        residents.save(resident); invite.usedBy=resident; invitations.save(invite);
        audit.log(resident,"ACCOUNT_REGISTERED",resident.id); events.changedAfterCommit();
        return profile(resident);
    }
    public void verifyPassword(String password) {
        if(password==null || password.length()<12 || password.length()>128 || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use a password of at least 12 characters and at most 72 UTF-8 bytes.");
    }
    @Transactional
    public InviteView makeInvite(Resident actor) {
        byte[] bytes=new byte[24]; random.nextBytes(bytes);
        String code=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Invitation i=new Invitation(); i.codeLookup=crypto.lookup(code); i.expiresAt=Instant.now().plusSeconds(7*86400);
        invitations.save(i); audit.log(actor,"INVITATION_CREATED",i.id);
        return new InviteView(code,i.expiresAt);
    }
    public Resident require(UUID id) { return residents.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in again.")); }
    public List<ResidentBrief> residentList() {
        return residents.findByRoleOrderByFullNameAsc(Resident.Role.RESIDENT).stream()
            .map(r -> new ResidentBrief(r.id,r.fullName,crypto.decrypt(r.emailCiphertext))).toList();
    }
}
