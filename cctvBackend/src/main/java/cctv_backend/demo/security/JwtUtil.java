package cctv_backend.demo.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal HS256 JSON Web Token implementation (no extra library needed).
 * The Python AI service verifies the same token with the same secret.
 */
@Component
public class JwtUtil {

    private static final Pattern UID = Pattern.compile("\"uid\":(\\d+)");
    private static final Pattern EXP = Pattern.compile("\"exp\":(\\d+)");

    private final byte[] secret;
    private final long expirySeconds;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.expiry-hours:24}") long expiryHours) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expirySeconds = expiryHours * 3600;
    }

    public String generate(Long userId, String email) {
        long exp = Instant.now().getEpochSecond() + expirySeconds;
        String safeEmail = email.replace("\\", "\\\\").replace("\"", "\\\"");
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64("{\"uid\":" + userId + ",\"exp\":" + exp + ",\"sub\":\"" + safeEmail + "\"}");
        return header + "." + payload + "." + sign(header + "." + payload);
    }

    /** Returns the user id if the token is valid and not expired, otherwise null. */
    public Long verifyAndGetUserId(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return null;
            byte[] expected = sign(parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(expected, parts[2].getBytes(StandardCharsets.UTF_8))) return null;

            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Matcher uid = UID.matcher(payload);
            Matcher exp = EXP.matcher(payload);
            if (!uid.find() || !exp.find()) return null;
            if (Long.parseLong(exp.group(1)) < Instant.now().getEpochSecond()) return null;
            return Long.parseLong(uid.group(1));
        } catch (Exception e) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign token", e);
        }
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
