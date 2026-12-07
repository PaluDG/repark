package com.repark.config;

import com.repark.model.Resident;
import com.repark.repo.ResidentRepository;
import com.repark.security.EmailCrypto;
import com.repark.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminBootstrap {
    @Bean CommandLineRunner seedAdmin(ResidentRepository residents,EmailCrypto crypto,PasswordEncoder passwords,
            AuthService auth,@Value("${app.admin.email}") String email,@Value("${app.admin.password}") String password,
            @Value("${app.admin.name}") String name) {
        return args -> {
            if(email.isBlank() || password.isBlank()) throw new IllegalStateException("ADMIN_EMAIL and ADMIN_PASSWORD must be set");
            auth.verifyPassword(password);
            String index=crypto.lookup(email);
            if(residents.findByEmailLookup(index).isEmpty()) {
                Resident admin=new Resident(); admin.fullName=name.strip(); admin.emailLookup=index;
                admin.emailCiphertext=crypto.encrypt(email); admin.passwordHash=passwords.encode(password);
                admin.role=Resident.Role.ADMIN; residents.save(admin);
            }
        };
    }
}
