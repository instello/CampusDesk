package in.campus.desk.backend.module.campus.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CampusReview {
    private CampusReview() {}

    public enum Decision { APPROVE, DECLINE, REQUEST_INFORMATION }

    public record DecisionRequest(@NotNull Decision decision, @Nullable String question, @Nullable String reason) {}

    public record ReviewQueue(List<ReviewSummary> items) {}

    public record ReviewSummary(UUID id, String campusName, String campusLocation, String fullName,
                                String email, Status status, Instant updatedAt) {}

    public record ReviewRound(String question, String askedBy, Instant askedAt,
                              @Nullable String reply, @Nullable Instant repliedAt) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ReviewDetail(UUID id, String campusName, String campusLocation, String officialWebsite,
                               String fullName, String email, String jobTitle, Status status, Instant createdAt,
                               List<ReviewRound> clarificationHistory, @Nullable String reason,
                               @Nullable String reviewer, @Nullable Instant decidedAt, @Nullable String workspaceUrl) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record DecisionResult(UUID id, Status status, @Nullable UUID campusId, @Nullable String campusSlug,
                                 @Nullable String workspaceUrl) {}
}
