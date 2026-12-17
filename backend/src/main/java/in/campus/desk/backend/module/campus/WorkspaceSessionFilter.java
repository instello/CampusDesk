package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.SessionCookies;
import in.campus.desk.backend.module.auth.SessionFilter;
import in.campus.desk.backend.module.campus.service.WorkspaceService;
import org.springframework.security.web.util.matcher.RequestMatcher;

public final class WorkspaceSessionFilter extends SessionFilter {
    public WorkspaceSessionFilter(WorkspaceService service, RequestMatcher routes) {
        super(routes, SessionCookies.WORKSPACE, "ROLE_CAMPUS_MEMBER", service::sessionEmail);
    }
}
