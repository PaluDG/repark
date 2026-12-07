package com.repark.config;

import org.springframework.context.annotation.*;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
    @Bean SecurityContextRepository contextRepository() { return new HttpSessionSecurityContextRepository(); }
    @Bean SecurityFilterChain filterChain(HttpSecurity http,SecurityContextRepository contextRepository) throws Exception {
        return http
            .csrf(csrf -> csrf.spa())
            .securityContext(context -> context.securityContextRepository(contextRepository).requireExplicitSave(true))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            // Missing/expired sessions are 401. Invalid CSRF tokens or actual
            // authorization failures are 403, with distinct safe messages.
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request,response,exception) ->
                    jsonError(response,401,"Your session has ended. Please sign in again."))
                .accessDeniedHandler((request,response,exception) ->
                    jsonError(response,403,exception instanceof CsrfException
                        ? "Security token expired. Please refresh this page and try again."
                        : "This account does not have permission for that action.")))
            .authorizeHttpRequests(auth -> auth
                // MVC may dispatch an unexpected exception to /error.
                // Do not turn that real 500/404 into a misleading 403.
                // This permits only the container's INTERNAL ERROR dispatch;
                // ordinary requests to /error remain denied.
                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
                .requestMatchers(HttpMethod.GET,"/api/auth/csrf","/actuator/health").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/auth/login","/api/auth/register").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().denyAll())
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .build();
    }
    private static void jsonError(HttpServletResponse response,int status,String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setHeader("Cache-Control","no-store");
        response.getWriter().write("{\"message\":\""+message+"\"}");
    }
}
