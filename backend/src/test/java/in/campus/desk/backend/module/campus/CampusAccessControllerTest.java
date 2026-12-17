package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.AuthMailer;
import in.campus.desk.backend.module.campus.entity.CampusAccessClarification;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.repository.CampusAccessClarificationRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccessRequestRepository;
import in.campus.desk.backend.module.campus.service.CampusAuthService;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "campusdesk.platform.otp-secret=test-only-secret-for-email-codes-12345"})
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class CampusAccessControllerTest {
    private static final String PATH = "/api/campus-access/requests";
    private static final String BODY = """
            {"fullName":"Sam Lee","jobTitle":"Registrar","campusName":"Example Campus",
             "officialWebsite":"https://example.edu","campusLocation":"Bengaluru"}
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired CampusAuthService auth;
    @Autowired CampusAccessRequestRepository requests;
    @Autowired CampusAccessClarificationRepository clarifications;
    @Autowired PlatformAdminRepository admins;
    @MockitoBean AuthMailer mailer;

    @Test
    void createsForSessionOwnerAndReturnsCurrentStatusOnRetry() throws Exception {
        String email = "rep@example.edu";
        Cookie session = signIn(email);
        mvc.perform(submit(BODY).cookie(session).param("email", "other@example.edu"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.created").doesNotExist());
        var saved = requests.findByEmailAddress(email).orElseThrow();
        saved.setStatus(Status.NEEDS_INFORMATION);
        requests.save(saved);

        mvc.perform(submit(BODY.replace("Example Campus", "Different Campus")).cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId().toString()))
                .andExpect(jsonPath("$.status").value("NEEDS_INFORMATION"))
                .andExpect(jsonPath("$.created").doesNotExist());
        assertThat(requests.findById(saved.getId()).orElseThrow().getProposedCampusName()).isEqualTo("Example Campus");
    }

    @Test
    void rejectsInvalidFieldsAndWebsiteBeforeCreatingARequest() throws Exception {
        String email = "invalid@example.edu";
        Cookie session = signIn(email);
        mvc.perform(submit(BODY.replace("Registrar", " ")).cookie(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].target").value("jobTitle"));
        mvc.perform(submit(BODY.replace("https://example.edu", "invalid")).cookie(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        assertThat(requests.findByEmailAddress(email)).isEmpty();
    }

    @Test
    void requiresCsrfAndAnActiveSetupSession() throws Exception {
        Cookie session = signIn("signed-out@example.edu");
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY).cookie(session))
                .andExpect(status().isForbidden());
        mvc.perform(submit(BODY)).andExpect(status().isUnauthorized());
        auth.signOut(session.getValue());
        mvc.perform(submit(BODY).cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void listUsesTheSetupPrincipalEvenWithAnotherEmailAndPlatformCookie() throws Exception {
        Cookie owner = signIn("owner@example.edu");
        Cookie other = signIn("other@example.edu");
        mvc.perform(submit(BODY).cookie(owner).param("email", "other@example.edu"))
                .andExpect(status().isCreated());
        var saved = requests.findByEmailAddress("owner@example.edu").orElseThrow();

        mvc.perform(get(PATH).cookie(other).param("email", "owner@example.edu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get(PATH).cookie(new Cookie("platform_session", "a".repeat(43)), owner)
                        .param("email", "other@example.edu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(saved.getId().toString()))
                .andExpect(jsonPath("$.items[0].campusName").value("Example Campus"))
                .andExpect(jsonPath("$.items[0].status").value("PENDING_REVIEW"));
    }

    @Test
    void listRejectsMissingRevokedAndPlatformOnlySessions() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        Cookie session = signIn("revoked@example.edu");
        mvc.perform(get(PATH).cookie(new Cookie("platform_session", session.getValue())))
                .andExpect(status().isUnauthorized());
        auth.signOut(session.getValue());
        mvc.perform(get(PATH).cookie(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void onlyTheOwnerCanReplyAndTheFirstReplyClosesTheRound() throws Exception {
        String email = "clarification@example.edu";
        Cookie owner = signIn(email);
        Cookie other = signIn("another-rep@example.edu");
        mvc.perform(submit(BODY).cookie(owner)).andExpect(status().isCreated());
        var request = requests.findByEmailAddress(email).orElseThrow();
        request.setStatus(Status.NEEDS_INFORMATION);
        requests.save(request);
        String reviewer = "reviewer@example.test";
        admins.provision(reviewer);
        var round = clarifications.save(CampusAccessClarification.builder()
                .request(request).askedBy(admins.findById(reviewer).orElseThrow())
                .question("Who authorized you?").build());
        String path = PATH + "/" + request.getId() + "/reply";
        String body = """
                {"reply":"The principal."}
                """;

        mvc.perform(csrfPost(path, body).cookie(other).param("email", email))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(csrfPost(path, body).cookie(owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(request.getId().toString()))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
        mvc.perform(csrfPost(path, body.replace("principal", "dean")).cookie(owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        assertThat(clarifications.findById(round.getId()).orElseThrow().getReply()).isEqualTo("The principal.");
    }

    @Test
    void replyRequiresCsrfSessionAndValidInput() throws Exception {
        Cookie session = signIn("reply-validation@example.edu");
        String path = PATH + "/" + UUID.randomUUID() + "/reply";
        String body = """
                {"reply":"Answer"}
                """;
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body).cookie(session))
                .andExpect(status().isForbidden());
        mvc.perform(csrfPost(path, body)).andExpect(status().isUnauthorized());
        mvc.perform(csrfPost(PATH + "/invalid/reply", body).cookie(session)).andExpect(status().isBadRequest());
        mvc.perform(csrfPost(path, body.replace("Answer", "  ")).cookie(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].target").value("reply"));
        mvc.perform(csrfPost(path, "{}").cookie(session)).andExpect(status().isBadRequest());
        mvc.perform(csrfPost(path, body).cookie(session)).andExpect(status().isNotFound());
    }

    private Cookie signIn(String email) {
        var code = ArgumentCaptor.forClass(String.class);
        auth.requestCode(email, "192.0.2.1");
        verify(mailer).sendOneTimeCodeEmail(eq(email), code.capture());
        return new Cookie("campus_setup_session", auth.verify(email, code.getValue(), "192.0.2.1", null));
    }

    private MockHttpServletRequestBuilder submit(String body) throws Exception {
        return csrfPost(PATH, body);
    }

    private MockHttpServletRequestBuilder csrfPost(String path, String body) throws Exception {
        var csrf = mvc.perform(get("/api/csrf")).andReturn().getResponse();
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body)
                .cookie(Objects.requireNonNull(csrf.getCookie("XSRF-TOKEN")))
                .header("X-XSRF-TOKEN", mapper.readTree(csrf.getContentAsString()).get("token").asString());
    }
}
