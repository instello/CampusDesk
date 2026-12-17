package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.campus.dto.CampusReview.*;
import in.campus.desk.backend.module.campus.entity.*;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.repository.*;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import in.campus.desk.backend.notifications.Mailer;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CampusReviewService {
    private final CampusAccessRequestRepository requests;
    private final CampusAccessClarificationRepository rounds;
    private final PlatformAdminRepository admins;
    private final CampusRepository campuses;
    private final CampusMemberRepository members;
    private final WorkspaceLinks links;
    private final ApplicationEventPublisher events;
    private final Mailer mailer;

    @Transactional(readOnly = true)
    public ReviewQueue list(@Nullable Status status) {
        var rows = status == null ? requests.findAllByOrderByUpdatedAtDesc()
                : requests.findByStatusOrderByUpdatedAtDesc(status);
        return new ReviewQueue(rows.stream().map(r -> new ReviewSummary(r.getId(), r.getProposedCampusName(),
                r.getLocation(), r.getFullName(), r.getEmailAddress(), r.getStatus(), r.getUpdatedAt())).toList());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReviewDetail detail(UUID id) {
        var r = requests.findById(id).orElseThrow(CampusReviewService::missing);
        var history = rounds.findByRequestOrderByAskedAtAsc(r).stream()
                .map(q -> new ReviewRound(q.getQuestion(), q.getAskedBy().getEmail(), q.getAskedAt(),
                        q.getReply(), q.getRepliedAt())).toList();
        return new ReviewDetail(id, r.getProposedCampusName(), r.getLocation(), r.getOfficialWebsite(),
                r.getFullName(), r.getEmailAddress(), r.getJobTitle(), r.getStatus(), r.getCreatedAt(), history,
                r.getRejectedReason(), r.getApprover() == null ? null : r.getApprover().getEmail(),
                r.getDecidedAt(), r.getApprovedCampus() == null ? null : links.forCampus(r.getApprovedCampus()));
    }

    @Transactional
    public DecisionResult decide(String email, UUID id, DecisionRequest input) {
        var admin = admins.findById(email).filter(a -> a.isActive()).orElseThrow(() ->
                new ApiProblemException(HttpStatus.FORBIDDEN, ProblemCode.FORBIDDEN, "Platform access is required."));
        var request = requests.findLockedById(id).orElseThrow(CampusReviewService::missing);
        if (request.getStatus() != Status.PENDING_REVIEW) {
            throw conflict("This request is no longer pending review.");
        }

        String message = switch (input.decision()) {
            case REQUEST_INFORMATION -> {
                String question = required(input.question(), "A clarification question is required.");
                rounds.save(CampusAccessClarification.builder().request(request).askedBy(admin).question(question).build());
                request.setStatus(Status.NEEDS_INFORMATION);
                yield "Please return to campus setup to answer this question:\n\n" + question;
            }
            case DECLINE -> {
                String reason = required(input.reason(), "A decline reason is required.");
                request.setRejectedReason(reason);
                request.setStatus(Status.DECLINED);
                yield "Your campus setup request was declined.\n\n" + reason;
            }
            case APPROVE -> {
                Campus campus = createCampus(request);
                members.save(CampusMember.builder().campus(campus).campusAccount(request.getRequester())
                        .role(CampusMember.Role.CAMPUS_ADMIN).build());
                request.setApprovedCampus(campus);
                request.setStatus(Status.APPROVED);
                yield "Your campus is approved. Sign in with this email to open your workspace:\n\n" + links.forCampus(campus);
            }
        };
        if (request.getStatus() != Status.NEEDS_INFORMATION) {
            request.setApprover(admin);
            request.setDecidedAt(Instant.now());
        }
        events.publishEvent(new ReviewNotice(request.getEmailAddress(), message));
        var campus = request.getApprovedCampus();
        return campus == null ? new DecisionResult(id, request.getStatus(), null, null, null)
                : new DecisionResult(id, request.getStatus(), campus.getId(), campus.getSlug(), links.forCampus(campus));
    }

    private Campus createCampus(CampusAccessRequest request) {
        String base = Normalizer.normalize(request.getProposedCampusName(), Normalizer.Form.NFKD)
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        String slug = (base.isEmpty() ? "campus" : base.substring(0, Math.min(80, base.length())))
                + "-" + request.getId().toString().substring(0, 12);
        try {
            // Rely on the unique campus key even when two different applications are approved concurrently.
            return campuses.saveAndFlush(Campus.builder().name(request.getProposedCampusName()).slug(slug)
                    .officialWebsite(request.getOfficialWebsite()).location(request.getLocation())
                    .campusKey(request.getCampusKey()).build());
        } catch (DataIntegrityViolationException duplicate) {
            throw conflict("A workspace already exists for this campus.");
        }
    }

    private static String required(@Nullable String text, String message) {
        if (text == null || text.isBlank()) {
            throw new ApiProblemException(HttpStatus.BAD_REQUEST, ProblemCode.BAD_REQUEST, message);
        }
        return text.strip();
    }

    private static ApiProblemException missing() {
        return new ApiProblemException(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, "Request not found.");
    }

    private static ApiProblemException conflict(String message) {
        return new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT, message);
    }

    record ReviewNotice(String recipient, String body) {}

    @TransactionalEventListener
    public void notifyRequester(ReviewNotice notice) {
        mailer.sendSimpleEmail(notice.recipient(), "CampusDesk campus setup update", notice.body());
    }
}
