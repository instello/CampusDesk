package in.campus.desk.backend.module.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

@Component
public class OtpEncoder {
    private final byte[] secret;

    OtpEncoder(@Value("${campusdesk.platform.otp-secret}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Binds the code to the normalized email and current access version using HMAC-SHA256.
     * A change to the access version invalidates outstanding codes.
     */
    public String encode(AuthScope scope, String email, long version, String code) {
        if (secret.length < 32) {
            throw new IllegalStateException("CAMPUSDESK_OTP_SECRET must be configured for sign-in.");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, mac.getAlgorithm()));
            String input = version + ":" + email + ":" + code;
            if (scope != AuthScope.PLATFORM) {
                input = scope.prefix + input;
            }
            byte[] digest = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not hash the sign-in code.", exception);
        }
    }
}
