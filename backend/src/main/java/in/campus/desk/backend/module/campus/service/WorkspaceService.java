package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import in.campus.desk.backend.module.campus.repository.CampusMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkspaceService {
    private final CampusMemberRepository members;

    public record Workspace(UUID id, String name, String location, String email, CampusMember.Role role) {}

    @Transactional(readOnly = true)
    public Workspace open(String email, String slug) {
        Optional<CampusMember> membership;
        try {
            membership = members.findByCampusIdAndAccountEmailAddressAndActiveTrue(UUID.fromString(slug), email);
        } catch (IllegalArgumentException notId) {
            membership = members.findByCampusSlugAndAccountEmailAddressAndActiveTrue(slug, email);
        }
        var member = membership
                .orElseThrow(() -> new ApiProblemException(HttpStatus.FORBIDDEN, ProblemCode.FORBIDDEN,
                        "This account does not belong to this campus."));
        var campus = member.getCampus();
        return new Workspace(campus.getId(), campus.getName(), campus.getLocation(), email, member.getRole());
    }
}
