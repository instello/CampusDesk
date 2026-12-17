package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.auth.SessionFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class PlatformSessionFilter extends SessionFilter {
    public static final String ROLE = "PLATFORM_ADMIN";

    public PlatformSessionFilter(AuthService auth, RequestMatcher routes) {
        super(routes, SessionCookies.PLATFORM, "ROLE_" + ROLE, auth::sessionEmail);
    }
}
