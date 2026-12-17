package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.module.auth.AuthMailer;
import in.campus.desk.backend.module.campus.dto.CampusReview.Decision;
import in.campus.desk.backend.module.campus.dto.CampusReview.DecisionRequest;
import in.campus.desk.backend.module.campus.dto.SubmitCampusAccessRequest;
import in.campus.desk.backend.module.campus.entity.CampusAccessRequest.Status;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import in.campus.desk.backend.module.campus.repository.*;
import in.campus.desk.backend.module.campus.service.CampusAccessService;
import in.campus.desk.backend.module.campus.service.CampusReviewService;
import in.campus.desk.backend.module.campus.service.CampusAuthService;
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
    @Autowired CampusAccountRepository accounts;
    @Autowired PlatformAdminRepository admins;
    @Autowired CampusAccessService access;
    @Autowired CampusAuthService setup;
    @Autowired CampusReviewService review;
    @Autowired CampusMemberRepository members;
    @Autowired CampusRepository campuses;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean AuthMailer codes;
    @MockitoBean Mailer mailer;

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
    void concurrentApprovalsGrantOnlyOneMembershipAndEmailTheSameWorkspaceLink() throws Exception {
        admins.provision(ADMIN);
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
                assertThat(member.getCampusAccount().getId()).isEqualTo(accounts
                        .findByEmailAddressAndEmailVerifiedAtIsNotNull(owner).orElseThrow().getId());
            });
            verify(mailer).sendSimpleEmail(eq(owner), anyString(), contains(item.workspaceUrl()));
            verify(mailer).sendSimpleEmail(anyString(), anyString(), anyString());
            verifyWorkspaceAccess(owner, item.campusSlug());
        }
    }

    private void verifyWorkspaceAccess(String owner, String slug) throws Exception {
        String url = "/api/campuses/" + slug;
        setup.requestCode(owner, "192.0.2.2");
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes).sendOneTimeCodeEmail(eq(owner), code.capture());
        String token = setup.verify(owner, code.getValue(), "192.0.2.2", null);
        mvc.perform(get(url).cookie(new Cookie("campus_setup_session", token), new Cookie("session", token)))
                .andExpect(status().isUnauthorized());
        mvc.perform(memberPost("/code", java.util.Map.of("email", owner))).andExpect(status().isAccepted());
        org.mockito.Mockito.verify(codes, org.mockito.Mockito.times(2)).sendOneTimeCodeEmail(eq(owner), code.capture());
        var session = mvc.perform(memberPost("/verify", java.util.Map.of("email", owner, "code", code.getValue())))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie("session");
        mvc.perform(get(url).cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CAMPUS_ADMIN")).andExpect(jsonPath("$.email").value(owner));
        mvc.perform(get("/api/campuses/different-campus").cookie(session)).andExpect(status().isForbidden());
        mvc.perform(memberPost("/sign-out", java.util.Map.of()).cookie(session)).andExpect(status().isNoContent());
        mvc.perform(get(url).cookie(session)).andExpect(status().isUnauthorized());
        assertThat(setup.sessionEmail(token)).contains(owner);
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
        auth.requestCode(ADMIN, "192.0.2.1");
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes).sendOneTimeCodeEmail(eq(ADMIN), code.capture());
        return new Cookie("platform_session", auth.verify(ADMIN, code.getValue(), "192.0.2.1", null));
    }

    private MockHttpServletRequestBuilder decide(String url, Cookie session, DecisionRequest body) throws Exception {
        var csrf = mvc.perform(get("/api/csrf")).andReturn().getResponse();
        return post(url + "/decision").cookie(session, csrf.getCookie("XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", mapper.readTree(csrf.getContentAsString()).get("token").asString())
                .contentType("application/json").content(mapper.writeValueAsBytes(body));
    }
}
