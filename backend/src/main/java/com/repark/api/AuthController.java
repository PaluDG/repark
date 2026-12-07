package com.repark.api;

import com.repark.api.ApiDtos.*;
import com.repark.model.Resident;
import com.repark.security.*;
import com.repark.service.AuthService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final LoginThrottle throttle;
    private final SecurityContextRepository contextRepo;
    public AuthController(AuthService auth,LoginThrottle throttle,SecurityContextRepository contextRepo) {
        this.auth=auth; this.throttle=throttle; this.contextRepo=contextRepo;
    }
    @GetMapping("/csrf") public Map<String,String> csrf(HttpServletRequest request) {
        // Accessing token materializes the XSRF-TOKEN cookie even for anonymous visitors.
        CsrfToken token=(CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return Map.of("token", token.getToken());
    }
    @GetMapping("/me") public Profile me(@AuthenticationPrincipal SessionUser user) {
        if(user==null) throw new org.springframework.web.server.ResponseStatusException(
            HttpStatus.UNAUTHORIZED,"Please sign in again.");
        return auth.profile(auth.require(user.id()));
    }
    @PostMapping("/login") public Profile login(@Valid @RequestBody Login data,HttpServletRequest request,HttpServletResponse response) {
        String key=request.getRemoteAddr()+":"+data.email().strip().toLowerCase(java.util.Locale.ROOT);
        throttle.check(key);
        Resident resident;
        try { resident=auth.authenticate(data.email(),data.password()); }
        catch(org.springframework.web.server.ResponseStatusException e) { throttle.fail(key); throw e; }
        throttle.success(key);
        request.getSession(true); request.changeSessionId();
        var principal=new SessionUser(resident.id,resident.fullName,resident.role.name());
        var authenticated=new UsernamePasswordAuthenticationToken(principal,null,
            java.util.List.of(new SimpleGrantedAuthority("ROLE_"+resident.role.name())));
        SecurityContext ctx=SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(authenticated); SecurityContextHolder.setContext(ctx);
        contextRepo.saveContext(ctx,request,response);
        return auth.profile(resident);
    }
    @PostMapping("/register") public Profile register(@Valid @RequestBody Register data) { return auth.register(data); }
    @PostMapping("/logout") public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session=request.getSession(false); if(session!=null) session.invalidate();
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }
}
