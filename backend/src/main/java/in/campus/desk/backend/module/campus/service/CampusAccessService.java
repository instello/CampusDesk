package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.campus.dto.CampusAccessRequestList;
import in.campus.desk.backend.module.campus.dto.CampusAccessRequestResponse;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest;
import in.campus.desk.backend.module.campus.repository.CampusAccessClarificationRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccessRequestRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccountRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@Validated
@RequiredArgsConstructor
public class CampusAccessService {
    private final CampusAccountRepository accounts;
    private final CampusAccessRequestRepository requests;
    private final CampusAccessClarificationRepository clarifications;

    @Value("${campusdesk.public-url}")
    private String publicUrl;

    // Read the status and any open clarification from the same PostgreSQL snapshot.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CampusAccessRequestList listMyRequests(String email) {
        var account = accounts.findByEmailAddressAndEmailVerifiedAtIsNotNull(email)
                .orElseThrow(CampusAccessService::signInRequired);
        var items = requests.findByRequesterAndEmailAddress(account, email)
                .stream().map(this::toItem).toList();
        return new CampusAccessRequestList(items);
    }

    private CampusAccessRequestList.Item toItem(CampusAccessRequest request) {
        var item = CampusAccessRequestList.Item.builder()
                .id(request.getId())
                .campusName(request.getProposedCampusName())
                .status(request.getStatus());
        switch (request.getStatus()) {
            case PENDING_REVIEW -> { }
            case NEEDS_INFORMATION -> item.question(clarifications.findByRequestAndReplyIsNull(request)
                    .orElseThrow().getQuestion());
            case DECLINED -> item.reason(request.getRejectedReason());
            case APPROVED -> {
                var campus = request.getApprovedCampus();
                String url = UriComponentsBuilder.fromUriString(publicUrl)
                        .pathSegment("campuses", campus.getSlug()).build().encode().toUriString();
                item.campusId(campus.getId()).campusSlug(campus.getSlug()).workspaceUrl(url);
            }
        }
        return item.build();
    }

    public record Submission(UUID id, CampusAccessRequest.Status status, boolean created) {}

    @Transactional
    public Submission submit(String email, @NotNull @Valid SubmitCampusAccessRequest input) {
        String website = input.officialWebsite().strip();
        String host = websiteHost(website);

        // Lock the account before checking for an existing request, even on the first submission.
        var account = accounts.findLockedByEmailAddressAndEmailVerifiedAtIsNotNull(email)
                .orElseThrow(CampusAccessService::signInRequired);
        var existing = requests.findByEmailAddress(email);
        if (existing.isPresent()) {
            var request = existing.get();
            return new Submission(request.getId(), request.getStatus(), false);
        }

        var request = requests.save(CampusAccessRequest.builder()
                .requester(account)
                .emailAddress(email)
                .fullName(input.fullName().strip())
                .jobTitle(input.jobTitle().strip())
                .proposedCampusName(input.campusName().strip())
                .officialWebsite(website)
                .location(input.campusLocation().strip())
                .campusKey(host + "\n" + normalize(input.campusName()) + "\n" + normalize(input.campusLocation()))
                .build());
        return new Submission(request.getId(), request.getStatus(), true);
    }

    @Transactional
    public CampusAccessRequestResponse replyToClarification(String email, UUID requestId, String reply) {
        if (requestId == null || reply == null || reply.isBlank()) {
            throw new ApiProblemException(HttpStatus.BAD_REQUEST, ProblemCode.BAD_REQUEST,
                    "A request ID and a non-blank reply are required.");
        }

        var account = accounts.findByEmailAddressAndEmailVerifiedAtIsNotNull(email)
                .orElseThrow(CampusAccessService::signInRequired);
        // Serialize replies and review decisions before checking the current round.
        var request = requests.findLockedByIdAndRequesterAndEmailAddress(requestId, account, email)
                .orElseThrow(() -> new ApiProblemException(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND,
                        "Campus access request not found."));
        if (request.getStatus() != CampusAccessRequest.Status.NEEDS_INFORMATION) {
            throw noOpenClarification();
        }

        var round = clarifications.findByRequestAndReplyIsNull(request)
                .orElseThrow(CampusAccessService::noOpenClarification);
        round.setReply(reply.strip());
        round.setRepliedAt(Instant.now());
        request.setStatus(CampusAccessRequest.Status.PENDING_REVIEW);
        return new CampusAccessRequestResponse(request.getId(), request.getStatus());
    }

    private static ApiProblemException noOpenClarification() {
        return new ApiProblemException(HttpStatus.CONFLICT, ProblemCode.CONFLICT,
                "This request is not awaiting a clarification reply.");
    }

    private static ApiProblemException signInRequired() {
        return new ApiProblemException(HttpStatus.UNAUTHORIZED, ProblemCode.UNAUTHORIZED,
                "A verified campus setup session is required.");
    }

    private static String websiteHost(String website) {
        try {
            URI uri = new URI(website);
            if (("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null && uri.getPort() <= 65535) {
                return uri.getHost().toLowerCase(Locale.ROOT).replaceFirst("[.]$", "");
            }
        } catch (URISyntaxException ignored) {
            // Malformed and unsupported URLs produce the same input error.
        }
        throw new ApiProblemException(HttpStatus.BAD_REQUEST, ProblemCode.BAD_REQUEST,
                "Enter a valid HTTP or HTTPS campus website.");
    }

    private static String normalize(String value) {
        return value.replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT);
    }
}
