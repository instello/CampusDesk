package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.auth.SessionFilter;
import in.campus.desk.backend.module.campus.service.CampusAuthService;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class CampusSessionFilter extends SessionFilter {
    public static final String ROLE = "CAMPUS_SETUP";

    public CampusSessionFilter(CampusAuthService auth, RequestMatcher routes) {
        super(routes, SessionCookies.CAMPUS_SETUP, "ROLE_" + ROLE, auth::sessionEmail);
    }
}
