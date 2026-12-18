package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.module.auth.Account;
import in.campus.desk.backend.module.auth.AccountRepository;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusAccessClarification;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest;
import in.campus.desk.backend.module.campus.service.CampusAccessService;
import in.campus.desk.backend.module.platformAuth.PlatformAdmin;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "campusdesk.public-url=https://campusdesk.example/"})
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
@Transactional
class CampusAccessListTest {
    private static final String EMAIL = "rep@example.edu";
    @Autowired CampusAccessService service;
    @Autowired AccountRepository accounts;
    @Autowired EntityManager entities;
    @Autowired ObjectMapper mapper;

    @Test
    void rejectsUnverifiedAccount() {
        entities.persist(Account.builder().emailAddress(EMAIL).build());
        assertUnauthorized();
    }

    @Test
    void returnsOnlyTheCurrentRepresentativesRequest() {
        submit("other@example.edu");
        accounts.verifyEmail(EMAIL);
        assertThat(service.listMyRequests(EMAIL).items()).isEmpty();

        var request = submit(EMAIL);
        var result = service.listMyRequests(EMAIL);
        assertThat(result.items()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(request.getId());
            assertThat(item.campusName()).isEqualTo("Example Campus");
            assertThat(item.status()).isEqualTo(Status.PENDING_REVIEW);
        });
        assertThat(mapper.writeValueAsString(result)).doesNotContain("question", "reason", "campusId",
                "campusSlug", "workspaceUrl", "emailAddress");
    }

    @Test
    void includesOnlyTheUnansweredQuestion() {
        var request = submit(EMAIL);
        var account = Account.builder().emailAddress("clarification-reviewer@example.test").build();
        entities.persist(account);
        var reviewer = PlatformAdmin.builder().account(account).email(account.getEmailAddress()).active(true).build();
        entities.persist(reviewer);
        entities.persist(CampusAccessClarification.builder().request(request).askedBy(reviewer)
                .question("Previous question").reply("Answered").repliedAt(Instant.now()).build());
        entities.persist(CampusAccessClarification.builder().request(request).askedBy(reviewer)
                .question("Who authorized you?").build());
        request.setStatus(Status.NEEDS_INFORMATION);
        entities.flush();
        entities.clear();
        assertThat(service.listMyRequests(EMAIL).items().getFirst().question()).isEqualTo("Who authorized you?");
    }

    @Test
    void includesTheDeclineReason() {
        var request = submit(EMAIL);
        request.setStatus(Status.DECLINED);
        request.setRejectedReason("Contact the campus admin.");
        var item = service.listMyRequests(EMAIL).items().getFirst();
        assertThat(item.reason()).isEqualTo("Contact the campus admin.");
        assertThat(item.workspaceUrl()).isNull();
    }

    @Test
    void includesTheApprovedCampusAndCanonicalWorkspaceLink() {
        var request = submit(EMAIL);
        var campus = Campus.builder().name("Example Campus").location("City").slug("example-campus")
                .officialWebsite(request.getOfficialWebsite()).campusKey(request.getCampusKey()).build();
        entities.persist(campus);
        request.setApprovedCampus(campus);
        request.setStatus(Status.APPROVED);
        entities.flush();
        entities.clear();
        var item = service.listMyRequests(EMAIL).items().getFirst();
        assertThat(item.campusId()).isEqualTo(campus.getId());
        assertThat(item.campusSlug()).isEqualTo("example-campus");
        assertThat(item.workspaceUrl()).isEqualTo("https://campusdesk.example/campuses/example-campus");
    }

    private CampusAccessRequest submit(String email) {
        accounts.verifyEmail(email);
        var result = service.submit(email, new SubmitCampusAccessRequest("Sam", "Dean", "Example Campus",
                "https://example.edu", "City"));
        return entities.find(CampusAccessRequest.class, result.id());
    }

    private void assertUnauthorized() {
        assertThatExceptionOfType(ApiProblemException.class).isThrownBy(() -> service.listMyRequests(EMAIL))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }
}
