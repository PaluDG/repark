package com.repark.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Envelope-free AES-256-GCM for email privacy; HMAC blind index supports unique logins. */
@Component
public class EmailCrypto {
    private final SecretKeySpec encryptionKey, lookupKey;
    private final SecureRandom random = new SecureRandom();

    public EmailCrypto(@Value("${app.crypto.encryption-key}") String enc, @Value("${app.crypto.lookup-key}") String lookup) {
        this.encryptionKey = readKey(enc,"EMAIL_ENCRYPTION_KEY", "AES");
        this.lookupKey = readKey(lookup,"EMAIL_LOOKUP_KEY", "HmacSHA256");
        if(Arrays.equals(this.encryptionKey.getEncoded(),this.lookupKey.getEncoded()))
            throw new IllegalStateException("Use two independent encryption and lookup keys");
    }
    private static SecretKeySpec readKey(String value,String label,String algorithm) {
        try {
            byte[] bytes = Base64.getDecoder().decode(value);
            if(bytes.length!=32) throw new IllegalArgumentException();
            return new SecretKeySpec(bytes,algorithm);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(label+" must be 32 cryptographically random bytes, base64 encoded");
        }
    }
    public String normalize(String email) { return email.strip().toLowerCase(Locale.ROOT); }
    public String lookup(String email) {
        try {
            Mac mac=Mac.getInstance("HmacSHA256"); mac.init(lookupKey);
            return HexFormat.of().formatHex(mac.doFinal(normalize(email).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    public String encrypt(String email) {
        try {
            byte[] iv = new byte[12]; random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,encryptionKey,new GCMParameterSpec(128,iv));
            byte[] ciphertext = cipher.doFinal(normalize(email).getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length+ciphertext.length];
            System.arraycopy(iv,0,payload,0,iv.length);
            System.arraycopy(ciphertext,0,payload,iv.length,ciphertext.length);
            return Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    public String decrypt(String stored) {
        try {
            byte[] payload = Base64.getDecoder().decode(stored);
            if(payload.length<29) throw new IllegalArgumentException("Invalid ciphertext");
            byte[] iv=Arrays.copyOfRange(payload,0,12);
            byte[] ciphertext=Arrays.copyOfRange(payload,12,payload.length);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,encryptionKey,new GCMParameterSpec(128,iv));
            return new String(cipher.doFinal(ciphertext),StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) { throw new IllegalStateException("Cannot decrypt email", e); }
    }
}
