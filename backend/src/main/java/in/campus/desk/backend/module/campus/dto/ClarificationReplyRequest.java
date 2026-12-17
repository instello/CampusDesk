package in.campus.desk.backend.module.campus.dto;

import jakarta.validation.constraints.NotBlank;

public record ClarificationReplyRequest(@NotBlank String reply) {}
