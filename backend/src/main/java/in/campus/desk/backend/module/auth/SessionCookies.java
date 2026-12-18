package in.campus.desk.backend.module.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import java.time.Duration;

public record SessionCookies(boolean secure) {
    public static final String SESSION = "session";

    public ResponseEntity<Void> issue(String token) {
        return response(token, AuthService.SESSION_LIFETIME);
    }

    public ResponseEntity<Void> clear() {
        return response("", Duration.ZERO);
    }

    private ResponseEntity<Void> response(String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(SESSION, value)
                .httpOnly(true).secure(secure).sameSite("Lax").path("/").maxAge(maxAge).build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }
}
