package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.entity.CampusAccount;
import in.campus.desk.backend.module.campus.repository.CampusAccessRequestRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccountRepository;
import in.campus.desk.backend.module.campus.service.CampusAccessService;
import in.campus.desk.backend.module.campus.service.CampusAccessService.Submission;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class CampusAccessServiceTest {
    private static final String EMAIL = "rep@example.edu";
    private static final SubmitCampusAccessRequest INPUT = new SubmitCampusAccessRequest(
            " Sam Lee ", "Registrar", "Example  Campus", "https://EXAMPLE.edu/about", " Bengaluru ");
    private static final SubmitCampusAccessRequest OTHER = new SubmitCampusAccessRequest(
            "Another Person", "Director", "Other", "https://other.edu", "Other City");

    @Autowired CampusAccessService service;
    @Autowired CampusAccountRepository accounts;
    @Autowired CampusAccessRequestRepository requests;

    @AfterEach
    void clear() {
        requests.deleteAll();
        accounts.deleteAll();
    }

    @Test
    void requiresAnExistingVerifiedAccount() {
        assertUnauthorized();
        accounts.save(CampusAccount.builder().emailAddress(EMAIL).build());
        assertUnauthorized();
        assertThat(requests.count()).isZero();
    }

    @ParameterizedTest
    @EnumSource(Status.class)
    void validRetryPreservesTheOriginalRequestInEveryStatus(Status status) {
        accounts.verifyEmail(EMAIL);
        var first = service.submit(EMAIL, INPUT);
        assertThat(first.created()).isTrue();
        assertThat(first.status()).isEqualTo(Status.PENDING_REVIEW);
        var request = requests.findById(first.id()).orElseThrow();
        request.setStatus(status);
        requests.save(request);

        assertThat(service.submit(EMAIL, OTHER)).isEqualTo(new Submission(first.id(), status, false));
        assertThat(requests.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getRequester().getId()).isEqualTo(accounts.findAll().getFirst().getId());
            assertThat(saved.getEmailAddress()).isEqualTo(EMAIL);
            assertThat(saved.getFullName()).isEqualTo("Sam Lee");
            assertThat(saved.getJobTitle()).isEqualTo("Registrar");
            assertThat(saved.getProposedCampusName()).isEqualTo("Example  Campus");
            assertThat(saved.getOfficialWebsite()).isEqualTo("https://EXAMPLE.edu/about");
            assertThat(saved.getLocation()).isEqualTo("Bengaluru");
        });
    }

    @Test
    void keysIgnoreWebsitePathsAndWhitespaceButDistinguishLocationsOnOneHost() {
        String key = submitFor(EMAIL, INPUT);
        assertThat(submitFor("second@example.edu", new SubmitCampusAccessRequest(
                "Sam", "Dean", "example campus", "http://example.edu./", "BENGALURU"))).isEqualTo(key);
        assertThat(submitFor("third@example.edu", new SubmitCampusAccessRequest(
                "Jo", "Dean", "example campus", "https://example.edu", "Mumbai"))).isNotEqualTo(key);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not a URL", "https:///missing-host", "file:///tmp/path", "https://user@example.edu"})
    void rejectsInvalidRetries(String website) {
        submitFor(EMAIL, INPUT);
        assertThatExceptionOfType(ApiProblemException.class)
                .isThrownBy(() -> service.submit(EMAIL, new SubmitCampusAccessRequest("Sam", "Dean", "College", website, "City")))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatExceptionOfType(ConstraintViolationException.class)
                .isThrownBy(() -> service.submit(EMAIL, new SubmitCampusAccessRequest(" ", "Dean", "College", "https://example.edu", "City")));
    }

    @Test
    void concurrentSubmissionsHaveOneWinner() throws Exception {
        accounts.verifyEmail(EMAIL);
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> race(start, INPUT));
            var second = pool.submit(() -> race(start, OTHER));
            var a = first.get(10, TimeUnit.SECONDS);
            var b = second.get(10, TimeUnit.SECONDS);
            assertThat(a.id()).isEqualTo(b.id());
            assertThat(a.created()).isNotEqualTo(b.created());
            assertThat(requests.findAll()).singleElement().satisfies(request ->
                    assertThat(request.getOfficialWebsite()).isEqualTo((a.created() ? INPUT : OTHER).officialWebsite()));
        }
    }

    private Submission race(CyclicBarrier start, SubmitCampusAccessRequest input) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        return service.submit(EMAIL, input);
    }

    private String submitFor(String email, SubmitCampusAccessRequest input) {
        accounts.verifyEmail(email);
        return requests.findById(service.submit(email, input).id()).orElseThrow().getCampusKey();
    }

    private void assertUnauthorized() {
        assertThatExceptionOfType(ApiProblemException.class).isThrownBy(() -> service.submit(EMAIL, INPUT))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }
}
