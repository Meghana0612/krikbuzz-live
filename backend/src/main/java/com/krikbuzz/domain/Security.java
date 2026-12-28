package com.krikbuzz.domain;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** PBKDF2 password hashes and HMAC-signed bearer tokens, using only the JDK. */
public final class Security {
    private static final int ITERATIONS = 210_000;
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    public record Claims(long userId, String role) {}

    private final byte[] secret;

    public Security(String secret) {
        if (secret == null || secret.length() < 32) throw new IllegalArgumentException("TOKEN_SECRET needs 32+ characters");
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public static String hashPassword(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return ENC.encodeToString(salt) + ":" + ENC.encodeToString(pbkdf2(password, salt));
    }

    public static boolean verifyPassword(String password, String stored) {
        String[] parts = stored.split(":");
        return MessageDigest.isEqual(DEC.decode(parts[1]), pbkdf2(password, DEC.decode(parts[0])));
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String issue(long userId, String role, long expiresAtMs) {
        String body = ENC.encodeToString((userId + ":" + role + ":" + expiresAtMs).getBytes(StandardCharsets.UTF_8));
        return body + "." + ENC.encodeToString(sign(body));
    }

    public Optional<Claims> verify(String token, long nowMs) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 2 || !MessageDigest.isEqual(sign(parts[0]), DEC.decode(parts[1]))) return Optional.empty();
            String[] f = new String(DEC.decode(parts[0]), StandardCharsets.UTF_8).split(":");
            if (Long.parseLong(f[2]) < nowMs) return Optional.empty();
            return Optional.of(new Claims(Long.parseLong(f[0]), f[1]));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
