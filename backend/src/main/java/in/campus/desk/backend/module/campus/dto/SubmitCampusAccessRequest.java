package in.campus.desk.backend.module.campus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitCampusAccessRequest(
        @NotBlank @Size(max = 255) String fullName,
        @NotBlank @Size(max = 255) String jobTitle,
        @NotBlank @Size(max = 255) String campusName,
        @NotBlank String officialWebsite,
        @NotBlank @Size(max = 255) String campusLocation
) {}
