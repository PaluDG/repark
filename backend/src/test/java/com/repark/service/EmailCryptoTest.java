package com.repark.service;

import com.repark.security.EmailCrypto;
import org.junit.jupiter.api.Test;
import java.util.Base64;
import static org.assertj.core.api.Assertions.assertThat;

class EmailCryptoTest {
    @Test void authenticatedEncryptionAndPrivateLookupWork() {
        byte[] enc=new byte[32], index=new byte[32];
        java.util.Arrays.fill(enc,(byte)0x45); java.util.Arrays.fill(index,(byte)0x77);
        EmailCrypto crypto=new EmailCrypto(Base64.getEncoder().encodeToString(enc),Base64.getEncoder().encodeToString(index));
        String one=crypto.encrypt(" Name@Example.COM ");
        String two=crypto.encrypt("name@example.com");
        assertThat(one).isNotEqualTo(two); // GCM random nonce
        assertThat(crypto.decrypt(one)).isEqualTo("name@example.com");
        assertThat(crypto.lookup("Name@Example.com")).isEqualTo(crypto.lookup("name@example.com"));
        assertThat(one).doesNotContain("example.com");
    }
}
