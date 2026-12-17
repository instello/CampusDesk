package in.campus.desk.backend.module.campus.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public record CampusAccessRequestList(List<Item> items) {
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(UUID id, String campusName, Status status,
                       @Nullable String question, @Nullable String reason,
                       @Nullable UUID campusId, @Nullable String campusSlug, @Nullable String workspaceUrl) {}
}
