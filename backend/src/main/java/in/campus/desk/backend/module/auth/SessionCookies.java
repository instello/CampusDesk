package in.campus.desk.backend.module.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import java.time.Duration;

public record SessionCookies(boolean secure) {
    public static final String WORKSPACE = "session";
    public static final String PLATFORM = "platform_session";
    public static final String CAMPUS_SETUP = "campus_setup_session";

    public ResponseEntity<Void> issue(String name, String token) {
        return response(name, token, EmailAuthService.SESSION_LIFETIME);
    }

    public ResponseEntity<Void> clear(String name) {
        return response(name, "", Duration.ZERO);
    }

    private ResponseEntity<Void> response(String name, String value, Duration maxAge) {
        String path = switch (name) {
            case PLATFORM, WORKSPACE -> "/";
            case CAMPUS_SETUP -> "/api/campus-access";
            default -> throw new IllegalArgumentException("Unknown session cookie");
        };
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true).secure(secure).sameSite("Lax").path(path).maxAge(maxAge).build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }
}
