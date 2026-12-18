package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.module.auth.AccountRepository;
import in.campus.desk.backend.module.auth.AuthMailer;
import in.campus.desk.backend.module.auth.AuthService;
import in.campus.desk.backend.module.campus.dto.CampusReview.Decision;
import in.campus.desk.backend.module.campus.dto.CampusReview.DecisionRequest;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import in.campus.desk.backend.module.campus.repository.*;
import in.campus.desk.backend.module.campus.service.CampusAccessService;
import in.campus.desk.backend.module.campus.service.CampusReviewService;
import in.campus.desk.backend.notifications.Mailer;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "campusdesk.platform.otp-secret=test-only-secret-for-email-codes-12345"})
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class CampusReviewTest {
    private static final String ADMIN = "review@example.test";
    private static final String PATH = "/api/platform/campus-access/requests";
    @Autowired AuthService auth;
    @Autowired AccountRepository accounts;
    @Autowired PlatformAdminRepository admins;
    @Autowired CampusAccessService access;
    @Autowired CampusReviewService review;
    @Autowired CampusMemberRepository members;
    @Autowired CampusRepository campuses;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean AuthMailer codes;
    @MockitoBean Mailer mailer;

    @Test
    @Transactional
    void oneAccountHasIndependentRolesAndLosesOnlyRevokedAccess() throws Exception {
        String email = "multi@example.edu";
        var session = signIn(email);
        admins.provision(email);
        var account = accounts.findByEmailAddress(email).orElseThrow();
        for (var role : java.util.List.of(CampusMember.Role.STAFF, CampusMember.Role.STUDENT)) {
            var slug = role.name().toLowerCase(java.util.Locale.ROOT);
            var campus = campuses.save(Campus.builder().name(slug).slug(slug).campusKey(slug)
                    .officialWebsite("https://example.edu").location("City").build());
            members.saveAndFlush(CampusMember.builder().campus(campus).account(account).role(role).build());
            mvc.perform(get("/api/campuses/" + slug).cookie(session)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value(role.name()));
        }
        mvc.perform(get("/api/auth/session").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.platformAdmin").value(true))
                .andExpect(jsonPath("$.memberships.length()").value(2));
        admins.findById(email).orElseThrow().setActive(false);
        admins.flush();
        mvc.perform(get(PATH).cookie(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/campuses/student").cookie(session)).andExpect(status().isOk());
        account.setActive(false);
        accounts.flush();
        mvc.perform(get("/api/auth/session").cookie(session)).andExpect(status().isUnauthorized());
        account.setActive(true);
        accounts.flush();
        mvc.perform(get("/api/campuses/staff").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void reviewRequiresPlatformSessionAndPreservesTheConversation() throws Exception {
        String owner = "dean@example.edu";
        var id = submit(owner, "West Campus");
        var url = PATH + "/" + id;
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).cookie(new Cookie("campus_setup_session", "x".repeat(43))))
                .andExpect(status().isUnauthorized());
        var session = login();
        mvc.perform(get(PATH).param("status", "PENDING_REVIEW").cookie(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[*].id", org.hamcrest.Matchers.hasItem(id.toString())));
        mvc.perform(post(url + "/decision").cookie(session)).andExpect(status().isForbidden());
        mvc.perform(decide(url, session, new DecisionRequest(Decision.DECLINE, null, "  ")))
                .andExpect(status().isBadRequest());
        mvc.perform(decide(PATH + "/" + UUID.randomUUID(), session, new DecisionRequest(Decision.APPROVE, null, null)))
                .andExpect(status().isNotFound());
        mvc.perform(decide(url, session, new DecisionRequest(Decision.REQUEST_INFORMATION, "Who approved?", null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("NEEDS_INFORMATION"));
        verify(mailer).sendSimpleEmail(eq(owner), anyString(), contains("Who approved?"));
        mvc.perform(decide(url, session, new DecisionRequest(Decision.APPROVE, null, null)))
                .andExpect(status().isConflict());
        access.replyToClarification(owner, id, "Registrar");
        mvc.perform(get(url).cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.clarificationHistory[0].reply").value("Registrar"))
                .andExpect(jsonPath("$.clarificationHistory[0].askedBy").value(ADMIN));
        mvc.perform(decide(url, session, new DecisionRequest(Decision.DECLINE, null, "Contact your admin.")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DECLINED"));
        assertThat(access.listMyRequests(owner).items().getFirst().reason()).isEqualTo("Contact your admin.");
        verify(mailer).sendSimpleEmail(eq(owner), anyString(), contains("Contact your admin."));
        mvc.perform(decide(url, session, new DecisionRequest(Decision.APPROVE, null, null)))
                .andExpect(status().isConflict());
    }

    @Test
    void repeatedSignInAttemptsStillRequireTheLatestValidCode() throws Exception {
        String email = "resend@example.edu";
        for (int i = 0; i < 4; i++) {
            mvc.perform(memberPost("/code", java.util.Map.of("email", email))).andExpect(status().isAccepted());
        }
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes, org.mockito.Mockito.times(4)).sendOneTimeCodeEmail(eq(email), code.capture());
        String wrong = "000000".equals(code.getValue()) ? "111111" : "000000";
        for (int i = 0; i < 6; i++) {
            mvc.perform(memberPost("/verify", java.util.Map.of("email", email, "code", wrong)))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(memberPost("/verify", java.util.Map.of("email", email, "code", code.getValue())))
                .andExpect(status().isNoContent()).andExpect(cookie().exists("session"));
    }

    @Test
    @Transactional
    void approvalUsesOnlyTheActiveAdminSessionAndCsrf() throws Exception {
        var url = PATH + "/" + submit("approval@example.edu", "Central Campus");
        var decision = new DecisionRequest(Decision.APPROVE, null, null);
        mvc.perform(decide(url, signIn("approval@example.edu"), decision)).andExpect(status().isForbidden());
        var admin = login();
        org.mockito.Mockito.clearInvocations(codes);
        mvc.perform(decide(url, admin, decision)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        org.mockito.Mockito.verifyNoInteractions(codes);
    }

    @Test
    void concurrentApprovalsGrantOnlyOneMembershipAndEmailTheSameWorkspaceLink() throws Exception {
        admins.provision(ADMIN);
        var one = signIn("one@example.edu");
        var two = signIn("two@example.edu");
        mvc.perform(get("/api/auth/session").cookie(one))
                .andExpect(status().isOk()).andExpect(jsonPath("$.memberships").isEmpty())
                .andExpect(jsonPath("$.platformAdmin").value(false));
        var first = submit("one@example.edu", "North Campus");
        var second = submit("two@example.edu", "north  campus");
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> approve(first, start));
            var b = pool.submit(() -> approve(second, start));
            boolean won = a.get(15, TimeUnit.SECONDS);
            assertThat(b.get(15, TimeUnit.SECONDS)).isNotEqualTo(won);
            String owner = won ? "one@example.edu" : "two@example.edu";
            assertThat(review.detail(won ? second : first).status()).isEqualTo(Status.PENDING_REVIEW);
            var item = access.listMyRequests(owner).items().getFirst();
            assertThat(item.status()).isEqualTo(Status.APPROVED);
            assertThat(campuses.count()).isOne();
            assertThat(members.findAll()).singleElement().satisfies(member -> {
                assertThat(member.getRole()).isEqualTo(CampusMember.Role.CAMPUS_ADMIN);
                assertThat(member.getCampus().getId()).isEqualTo(item.campusId());
                assertThat(member.getAccount().getId()).isEqualTo(accounts
                        .findByEmailAddressAndEmailVerifiedAtIsNotNull(owner).orElseThrow().getId());
            });
            verify(mailer).sendSimpleEmail(eq(owner), anyString(), contains(item.workspaceUrl()));
            verify(mailer).sendSimpleEmail(anyString(), anyString(), anyString());
            verifyWorkspaceAccess(owner, item.campusSlug(), won ? one : two);
        }
    }

    private Cookie signIn(String owner) {
        auth.requestCode(owner);
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes).sendOneTimeCodeEmail(eq(owner), code.capture());
        String token = auth.verify(owner, code.getValue(), null);
        return new Cookie("session", token);
    }

    private void verifyWorkspaceAccess(String owner, String slug, Cookie session) throws Exception {
        String url = "/api/campuses/" + slug;
        mvc.perform(get("/api/auth/session").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberships[0].slug").value(slug));
        mvc.perform(get(PATH).cookie(session)).andExpect(status().isForbidden());
        mvc.perform(get(url).cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CAMPUS_ADMIN")).andExpect(jsonPath("$.email").value(owner));
        mvc.perform(get("/api/campuses/different-campus").cookie(session)).andExpect(status().isForbidden());
        var membership = members.findAll().getFirst();
        mvc.perform(get("/api/campuses/" + membership.getCampus().getId()).cookie(session)).andExpect(status().isOk());
        membership.setActive(false);
        members.save(membership);
        mvc.perform(get(url).cookie(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/session").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberships").isEmpty());
        mvc.perform(memberPost("/sign-out", java.util.Map.of()).cookie(session)).andExpect(status().isNoContent());
        mvc.perform(get(url).cookie(session)).andExpect(status().isUnauthorized());
        assertThat(auth.sessionEmail(session.getValue())).isEmpty();
    }

    private MockHttpServletRequestBuilder memberPost(String path, Object body) throws Exception {
        var csrf = mvc.perform(get("/api/csrf")).andReturn().getResponse();
        return post("/api/auth" + path).cookie(csrf.getCookie("XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", mapper.readTree(csrf.getContentAsString()).get("token").asString())
                .contentType("application/json").content(mapper.writeValueAsBytes(body));
    }

    private boolean approve(UUID id, CyclicBarrier start) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            review.decide(ADMIN, id, new DecisionRequest(Decision.APPROVE, null, null));
            return true;
        } catch (ApiProblemException error) {
            assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            return false;
        }
    }

    private UUID submit(String email, String name) {
        accounts.verifyEmail(email);
        return access.submit(email, new SubmitCampusAccessRequest("Jo", "Dean", name, "https://example.edu", "City")).id();
    }

    private Cookie login() {
        admins.provision(ADMIN);
        auth.requestCode(ADMIN);
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes).sendOneTimeCodeEmail(eq(ADMIN), code.capture());
        return new Cookie("session", auth.verify(ADMIN, code.getValue(), null));
    }

    private MockHttpServletRequestBuilder decide(String url, Cookie session, DecisionRequest body) throws Exception {
        var csrf = mvc.perform(get("/api/csrf")).andReturn().getResponse();
        return post(url + "/decision").cookie(session, csrf.getCookie("XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", mapper.readTree(csrf.getContentAsString()).get("token").asString())
                .contentType("application/json").content(mapper.writeValueAsBytes(body));
    }
}
