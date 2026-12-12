package in.campus.desk.backend.module.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CodeRequest(@NotBlank @Email @Size(max = 254) String email) {
}
