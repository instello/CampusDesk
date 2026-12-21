package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.auth.AccountRepository;
import in.campus.desk.backend.module.auth.AuthService;
import in.campus.desk.backend.module.campus.dto.Students.*;
import in.campus.desk.backend.module.campus.entity.*;
import in.campus.desk.backend.module.campus.repository.*;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class StudentService {
    private final CampusRepository campuses;
    private final CampusMemberRepository members;
    private final AccountRepository accounts;
    private final StudentRepository students;

    private Campus requireAdmin(String email, String key) {
        Optional<Campus> found;
        try {
            found = campuses.findById(UUID.fromString(key));
        } catch (IllegalArgumentException notId) {
            found = campuses.findBySlug(key);
        }
        var campus = found.orElseThrow(() -> new ApiProblemException(HttpStatus.NOT_FOUND,
                ProblemCode.RESOURCE_NOT_FOUND, "Campus not found."));
        members.findByCampusIdAndAccountEmailAddressAndActiveTrue(campus.getId(), email)
                .filter(member -> member.getRole() == CampusMember.Role.CAMPUS_ADMIN)
                .orElseThrow(() -> new ApiProblemException(HttpStatus.FORBIDDEN,
                        ProblemCode.FORBIDDEN, "Campus Admin access is required."));
        return campus;
    }

    @Transactional(readOnly = true)
    public StudentPage list(String email, String key, @Nullable StudentStatus status, int page, int size) {
        var campus = requireAdmin(email, key);
        var result = students.list(campus.getId(), status == null ? null : status == StudentStatus.ACTIVE,
                PageRequest.of(page, size));
        return new StudentPage(result.map(StudentView::from).getContent(), page, size, result.getTotalElements());
    }

    public StudentView create(String email, String key, CreateStudent input) {
        var campus = requireAdmin(email, key);
        var address = AuthService.normalize(input.email());
        accounts.ensureAccount(address);
        var account = accounts.findByEmailAddress(address).orElseThrow();
        try {
            var member = members.saveAndFlush(CampusMember.builder().campus(campus).account(account)
                    .role(CampusMember.Role.STUDENT).build());
            var student = Student.builder().member(member).usn(input.usn()).fullName(input.fullName())
                    .normalizedUsn(input.usn().toLowerCase(Locale.ROOT)).build();
            return StudentView.from(students.saveAndFlush(student));
        } catch (DataIntegrityViolationException conflict) {
            if (!(conflict.getMostSpecificCause() instanceof java.sql.SQLException sql)
                    || !"23505".equals(sql.getSQLState())) throw conflict;
            throw new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT,
                    "This USN or email is already in use at this campus.");
        }
    }

    public void deactivate(String email, String key, UUID id) {
        var campus = requireAdmin(email, key);
        var student = students.findByIdAndMemberCampusId(id, campus.getId())
                .filter(s -> s.getMember().getRole() == CampusMember.Role.STUDENT)
                .orElseThrow(() -> new ApiProblemException(HttpStatus.NOT_FOUND,
                        ProblemCode.RESOURCE_NOT_FOUND, "Student not found."));
        student.getMember().setActive(false);
    }
}
