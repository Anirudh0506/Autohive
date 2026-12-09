package com.autohive.common.security;

import com.autohive.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * AES-256-GCM for sensitive fields such as driving licence numbers. The key comes from DATA_ENCRYPTION_KEY (base64, 32 bytes).
 * Outside production a key is derived from the JWT secret so local runs work. Production refuses to start without a real key.
 */
@Component
public class FieldEncryptor {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec key;

    public FieldEncryptor(AppProperties props, Environment env) {
        String configured = props.crypto() == null ? null : props.crypto().dataKey();
        byte[] raw;
        if (configured != null && !configured.isBlank()) {
            raw = Base64.getDecoder().decode(configured.trim());
            if (raw.length != 32) {
                throw new IllegalStateException("DATA_ENCRYPTION_KEY must be 32 bytes, base64 encoded (openssl rand -base64 32)");
            }
        } else if (env.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("DATA_ENCRYPTION_KEY is required in production");
        } else {
            try {
                raw = MessageDigest.getInstance("SHA-256").digest(("autohive-dev-data-key|" + props.jwt().secret()).getBytes(StandardCharsets.UTF_8));
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException(e);
            }
        }
        this.key = new SecretKeySpec(raw, "AES");
    }

    public String encrypt(String plain) {
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    public String decrypt(String encoded) {
        try {
            byte[] in = Base64.getDecoder().decode(encoded);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, in, 0, 12));
            return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Decryption failed", e);
        }
    }

    /** "DL0420110012345" becomes "•••••••••••2345". */
    public static String mask(String plain) {
        if (plain == null || plain.length() <= 4) {
            return "••••";
        }
        return "•".repeat(plain.length() - 4) + plain.substring(plain.length() - 4);
    }
}
