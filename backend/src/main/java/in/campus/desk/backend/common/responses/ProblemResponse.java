package in.campus.desk.backend.common.responses;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
@Schema(description = "A general API error.", additionalProperties = Schema.AdditionalPropertiesValue.FALSE,
        requiredProperties = {"title", "status", "detail", "instance", "code"})
public record ProblemResponse(
        @Schema(description = "Short summary of the problem")
        String title,
        @Schema(description = "HTTP status code")
        int status,
        @Schema(description = "Explanation of this occurrence")
        String detail,
        @Schema(description = "Request path without query parameters")
        String instance,
        @Schema(description = "Stable CampusDesk error code")
        ProblemCode code
) {
}
