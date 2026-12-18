package in.campus.desk.backend.module.campus.dto;

import in.campus.desk.backend.module.campus.entity.Student;
import jakarta.validation.constraints.*;

import java.util.List;
import java.util.UUID;

public final class Students {
    private Students() {}

    public enum StudentStatus { ACTIVE, INACTIVE }

    public record CreateStudent(@NotBlank @Size(max = 255) String usn,
                                @NotBlank @Size(max = 255) String fullName,
                                @NotBlank @Email @Size(max = 254) String email) {
        public CreateStudent {
            if (usn != null) usn = usn.strip();
            if (fullName != null) fullName = fullName.strip();
            if (email != null) email = email.strip();
        }
    }

    public record DeactivateStudent(@NotNull @AssertFalse Boolean active) {}

    public record StudentView(UUID id, String usn, String fullName, String email, StudentStatus status) {
        public static StudentView from(Student student) {
            var member = student.getMember();
            return new StudentView(student.getId(), student.getUsn(), student.getFullName(),
                    member.getAccount().getEmailAddress(), member.isActive() ? StudentStatus.ACTIVE : StudentStatus.INACTIVE);
        }
    }

    public record StudentPage(List<StudentView> items, int page, int size, long total) {}
}
