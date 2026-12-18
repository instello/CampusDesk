package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.module.auth.AccountRepository;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.CampusAccessClarification;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest;
import in.campus.desk.backend.module.campus.repository.CampusAccessClarificationRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccessRequestRepository;
import in.campus.desk.backend.module.campus.service.CampusAccessService;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;

import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "campusdesk.platform.seed-email="})
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class CampusAccessReplyTest {
    private static final String OWNER = "owner@example.edu";
    private static final String REVIEWER = "reviewer@example.test";

    @Autowired CampusAccessService service;
    @Autowired AccountRepository accounts;
    @Autowired CampusAccessRequestRepository requests;
    @Autowired CampusAccessClarificationRepository clarifications;
    @Autowired PlatformAdminRepository admins;

    private UUID requestId;

    @BeforeEach
    void submit() {
        accounts.verifyEmail(OWNER);
        requestId = service.submit(OWNER, new SubmitCampusAccessRequest(
                "Sam", "Dean", "Example Campus", "https://example.edu", "City")).id();
    }

    @AfterEach
    void clear() {
        clarifications.deleteAll();
        requests.deleteAll();
        admins.deleteAll();
        accounts.deleteAll();
    }

    @Test
    void answersOnlyTheOpenRoundAndReturnsToReview() {
        var first = ask("Who authorized you?");
        var result = service.replyToClarification(OWNER, requestId, "  The principal.  ");
        assertThat(result.id()).isEqualTo(requestId);
        assertThat(result.status()).isEqualTo(Status.PENDING_REVIEW);
        var saved = clarifications.findById(first.getId()).orElseThrow();
        assertThat(saved.getReply()).isEqualTo("The principal.");
        assertThat(saved.getRepliedAt()).isAfterOrEqualTo(saved.getAskedAt());
        assertThat(service.listMyRequests(OWNER).items().getFirst().question()).isNull();
        reject(OWNER, requestId, "Replacement", HttpStatus.CONFLICT);

        var second = ask("What is your role?");
        service.replyToClarification(OWNER, requestId, "Dean");
        var previous = clarifications.findById(first.getId()).orElseThrow();
        assertThat(previous.getReply()).isEqualTo("The principal.");
        assertThat(previous.getRepliedAt()).isEqualTo(saved.getRepliedAt());
        assertThat(clarifications.findById(second.getId()).orElseThrow().getReply()).isEqualTo("Dean");
    }

    @Test
    void hidesOtherApplicantsRequestsAndRejectsUnknownAccounts() {
        var round = ask("Who authorized you?");
        reject("missing@example.edu", requestId, "Answer", HttpStatus.UNAUTHORIZED);
        accounts.verifyEmail("other@example.edu");
        reject("other@example.edu", requestId, "Answer", HttpStatus.NOT_FOUND);
        reject(OWNER, UUID.randomUUID(), "Answer", HttpStatus.NOT_FOUND);
        assertThat(clarifications.findById(round.getId()).orElseThrow().getReply()).isNull();
        assertThat(request().getStatus()).isEqualTo(Status.NEEDS_INFORMATION);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  \t\n"})
    void invalidReplyLeavesTheQuestionOpen(String reply) {
        ask("Who authorized you?");
        reject(OWNER, requestId, reply, HttpStatus.BAD_REQUEST);
        assertThat(service.listMyRequests(OWNER).items().getFirst().question()).isEqualTo("Who authorized you?");
    }

    @ParameterizedTest
    @EnumSource(Status.class)
    void rejectsRequestsWithoutAnOpenRound(Status status) {
        var request = request();
        request.setStatus(status);
        requests.save(request);
        reject(OWNER, requestId, "Answer", HttpStatus.CONFLICT);
        assertThat(request().getStatus()).isEqualTo(status);
    }

    @Test
    void concurrentRepliesCannotOverwriteEachOther() throws Exception {
        var round = ask("Who authorized you?");
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> race(start, "First"));
            var second = pool.submit(() -> race(start, "Second"));
            var a = first.get(10, TimeUnit.SECONDS);
            var b = second.get(10, TimeUnit.SECONDS);
            assertThat(a).isNotEqualTo(b);
            assertThat(clarifications.findById(round.getId()).orElseThrow().getReply())
                    .isEqualTo(a ? "First" : "Second");
            assertThat(request().getStatus()).isEqualTo(Status.PENDING_REVIEW);
        }
    }

    private boolean race(CyclicBarrier start, String reply) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            service.replyToClarification(OWNER, requestId, reply);
            return true;
        } catch (ApiProblemException error) {
            assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            return false;
        }
    }

    private CampusAccessRequest request() {
        return requests.findById(requestId).orElseThrow();
    }

    private CampusAccessClarification ask(String question) {
        admins.provision(REVIEWER);
        var request = request();
        request.setStatus(Status.NEEDS_INFORMATION);
        requests.save(request);
        return clarifications.save(CampusAccessClarification.builder()
                .request(request).askedBy(admins.findById(REVIEWER).orElseThrow()).question(question).build());
    }

    private void reject(String email, UUID id, String reply, HttpStatus status) {
        assertThatExceptionOfType(ApiProblemException.class)
                .isThrownBy(() -> service.replyToClarification(email, id, reply))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }
}
