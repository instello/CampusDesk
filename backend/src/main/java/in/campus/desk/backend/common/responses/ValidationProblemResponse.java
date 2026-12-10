package in.campus.desk.backend.common.responses;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.List;

@Builder
@Schema(description = "A request with one or more field validation failures.",
        requiredProperties = {"title", "status", "detail", "instance", "code", "errors"})
public record ValidationProblemResponse(
        String title,
        @Schema(description = "HTTP status code", allowableValues = "400")
        int status,
        String detail,
        @Schema(description = "Request path without query parameters")
        String instance,
        @Schema(description = "Reserved CampusDesk field validation code")
        Code code,
        @ArraySchema(arraySchema = @Schema(description = "Field validation failures."), minItems = 1)
        List<Violation> errors
) {
    public enum Code {
        VALIDATION_ERROR
    }

    @Schema(requiredProperties = {"target", "type", "message"})
    public record Violation(
            @Schema(description = "Field or parameter path")
            String target,
            @Schema(description = "Violated validation rule")
            String type,
            @Schema(description = "Human-readable explanation of the violation")
            String message
    ) {
    }
}
