package in.campus.desk.backend.module.ticket;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

@Component
class TicketCursor {
    private final byte[] secret;

    TicketCursor(@Value("${campusdesk.platform.otp-secret}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    private static final int TOKEN_BYTES = 16 + 32; // UUID and SHA-256 MAC

    String encode(UUID id, String scope) {
        byte[] token = ByteBuffer.allocate(TOKEN_BYTES)
                .putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits())
                .put(signature(id, scope)).array();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    private byte[] signature(UUID id, String scope) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, mac.getAlgorithm()));
            return mac.doFinal(("ticket-feed:" + scope + ":" + id).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign ticket cursor", e);
        }
    }

    UUID decode(String cursor, String scope) {
        if (cursor.length() == TOKEN_BYTES * 4 / 3) {
            try {
                var token = ByteBuffer.wrap(Base64.getUrlDecoder().decode(cursor));
                if (token.remaining() == TOKEN_BYTES) {
                    var id = new UUID(token.getLong(), token.getLong());
                    byte[] supplied = new byte[token.remaining()];
                    token.get(supplied);
                    if (MessageDigest.isEqual(signature(id, scope), supplied)) return id;
                }
            } catch (IllegalArgumentException ignored) {
                // Malformed cursors and mismatched signatures have the same public error.
            }
        }
        throw new ApiProblemException(HttpStatus.BAD_REQUEST, ProblemCode.BAD_REQUEST, "Invalid ticket cursor.");
    }
}
