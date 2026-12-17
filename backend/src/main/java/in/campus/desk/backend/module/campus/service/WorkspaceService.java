package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.auth.EmailAuthService;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import in.campus.desk.backend.module.campus.repository.CampusMemberRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static in.campus.desk.backend.module.auth.AuthScope.WORKSPACE;

@Service
@RequiredArgsConstructor
public class WorkspaceService {
    private final EmailAuthService auth;
    private final CampusMemberRepository members;

    public void requestCode(String email, String ip) {
        auth.requestCode(WORKSPACE, email, ip, this::memberVersion);
    }

    public String verify(String email, String code, String ip, @Nullable String previous) {
        return auth.verify(WORKSPACE, email, code, ip, previous, this::memberVersion);
    }

    public void signOut(@Nullable String token) {
        auth.signOut(WORKSPACE, token);
    }

    public Optional<String> sessionEmail(@Nullable String token) {
        return auth.sessionEmail(WORKSPACE, token, this::memberVersion);
    }

    private Optional<Long> memberVersion(String email) {
        return members.verifiedAtForMember(email).map(Instant::toEpochMilli);
    }

    public record Workspace(UUID id, String name, String location, String email, CampusMember.Role role) {}

    @Transactional(readOnly = true)
    public Workspace open(String email, String slug) {
        var member = members.findByCampusSlugAndCampusAccountEmailAddress(slug, email)
                .orElseThrow(() -> new ApiProblemException(HttpStatus.FORBIDDEN, ProblemCode.FORBIDDEN,
                        "This account does not belong to this campus."));
        var campus = member.getCampus();
        return new Workspace(campus.getId(), campus.getName(), campus.getLocation(), email, member.getRole());
    }
}
