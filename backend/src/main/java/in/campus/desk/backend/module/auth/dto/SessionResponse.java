package in.campus.desk.backend.module.auth.dto;

import in.campus.desk.backend.module.campus.entity.CampusMember;
import java.util.List;
import java.util.UUID;

public record SessionResponse(
    UUID id, String email, boolean platformAdmin, List<Membership> memberships) {
  public record Membership(UUID campusId, String campusName, String slug, CampusMember.Role role) {}
}
