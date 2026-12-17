package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.campus.service.CampusAuthService;
import in.campus.desk.backend.module.platformAuth.AuthService;
import in.campus.desk.backend.module.auth.SecurityConfig;
import in.campus.desk.backend.module.auth.CsrfController;
import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import in.campus.desk.backend.module.auth.dto.CodeRequest;
import in.campus.desk.backend.module.auth.dto.VerifyRequest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

import java.security.Principal;
import java.util.Objects;
import java.util.Optional;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CampusAuthController.class, CsrfController.class}, properties = "campusdesk.platform.secure-cookie=true")
@Import({SecurityConfig.class, CampusAuthControllerTest.RequestProbe.class})
class CampusAuthControllerTest {
    @MockitoBean
    private AuthService platformAuth;

    private static final String BASE_PATH = "/api/campus-access/auth";
    private static final String EMAIL = "rep@example.edu";
    private static final String CODE = "012345";
    private static final String CLIENT_IP = "192.0.2.10";
    private static final String SESSION_COOKIE = "campus_setup_session";
    private static final String PREVIOUS_TOKEN = "a".repeat(43);
    private static final String NEW_TOKEN = "b".repeat(43);

    @MockitoBean
    private CampusAuthService authService;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void returnsCsrfTokenAndCookieToSignedOutCaller() throws Exception {
        mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(cookie().exists("XSRF-TOKEN"));
        verifyNoInteractions(authService);
    }

    @ParameterizedTest
    @ValueSource(strings = {EMAIL, "another.admin@example.org", "ADMIN@example.edu"})
    void acceptsCodeRequestsForValidEmailsWithoutASession(String email) throws Exception {
        mvc.perform(postWithCsrf("/code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new CodeRequest(email))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value("If eligible, you will receive a sign-in code."));
        verify(authService).requestCode(email, CLIENT_IP);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"not-an-email", " "})
    void rejectsInvalidCodeRequestEmails(String email) throws Exception {
        mvc.perform(postWithCsrf("/code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new CodeRequest(email))))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].target").value("email"));
        verifyNoInteractions(authService);
    }

    @Test
    void returnsTooManyRequestsWhenTheCodeRequestIsRateLimited() throws Exception {
        doThrow(new ApiProblemException(HttpStatus.TOO_MANY_REQUESTS, ProblemCode.TOO_MANY_REQUESTS,
                "Too many attempts. Try again later.")).when(authService).requestCode(EMAIL, CLIENT_IP);

        mvc.perform(postWithCsrf("/code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new CodeRequest(EMAIL))))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void setsSessionCookieAfterSuccessfulVerificationWithoutAnExistingSession() throws Exception {
        when(authService.verify(EMAIL, CODE, CLIENT_IP, null)).thenReturn(NEW_TOKEN);

        mvc.perform(postWithCsrf("/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new VerifyRequest(EMAIL, CODE))))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(cookie().value(SESSION_COOKIE, NEW_TOKEN))
                .andExpect(cookie().httpOnly(SESSION_COOKIE, true))
                .andExpect(cookie().secure(SESSION_COOKIE, true))
                .andExpect(cookie().path(SESSION_COOKIE, "/api/campus-access"))
                .andExpect(cookie().maxAge(SESSION_COOKIE, 8 * 60 * 60));
    }

    @Test
    void passesPreviousSessionToVerificationAndSetsItsReplacement() throws Exception {
        when(authService.verify(EMAIL, CODE, CLIENT_IP, PREVIOUS_TOKEN)).thenReturn(NEW_TOKEN);

        mvc.perform(postWithCsrf("/verify")
                        .cookie(new Cookie(SESSION_COOKIE, PREVIOUS_TOKEN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new VerifyRequest(EMAIL, CODE))))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value(SESSION_COOKIE, NEW_TOKEN));
        verify(authService).verify(EMAIL, CODE, CLIENT_IP, PREVIOUS_TOKEN);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"12345", "1234567", "12a456"})
    void rejectsMalformedVerificationCodes(String code) throws Exception {
        mvc.perform(postWithCsrf("/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new VerifyRequest(EMAIL, code))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].target").value("code"));
        verifyNoInteractions(authService);
    }

    @Test
    void returnsUnauthorizedWithoutSettingACookieWhenTheCodeIsRejected() throws Exception {
        when(authService.verify(EMAIL, CODE, CLIENT_IP, null))
                .thenThrow(new ApiProblemException(HttpStatus.UNAUTHORIZED, ProblemCode.UNAUTHORIZED,
                        "The sign-in code is invalid or expired."));

        mvc.perform(postWithCsrf("/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(new VerifyRequest(EMAIL, CODE))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(cookie().doesNotExist(SESSION_COOKIE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/code", "/verify", "/sign-out"})
    void rejectsPostRequestsWithoutCsrf(String path) throws Exception {
        mvc.perform(post(BASE_PATH + path))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verifyNoInteractions(authService);
    }

    @Test
    void revokesSessionAndExpiresCookieOnSignOut() throws Exception {
        mvc.perform(postWithCsrf("/sign-out").cookie(new Cookie(SESSION_COOKIE, PREVIOUS_TOKEN)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(cookie().value(SESSION_COOKIE, ""))
                .andExpect(cookie().maxAge(SESSION_COOKIE, 0));
        verify(authService).signOut(PREVIOUS_TOKEN);
    }

    @Test
    void signOutWithoutASessionStillExpiresTheCookie() throws Exception {
        mvc.perform(postWithCsrf("/sign-out").cookie(new Cookie("platform_session", PREVIOUS_TOKEN)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(SESSION_COOKIE, 0));
        verify(authService).signOut(null);
        verifyNoInteractions(platformAuth);
    }

    private static final String REQUESTS = "/api/campus-access/requests";

    // Test-only handlers expose the principal provided to the request workflow.
    @RestController
    static class RequestProbe {
        @GetMapping(REQUESTS)
        String list(Principal requester) {
            return requester.getName();
        }

        @PostMapping({REQUESTS, REQUESTS + "/{request}/reply"})
        String submit(Principal requester) {
            return requester.getName();
        }
    }

    @Test
    void listUsesOnlyTheSetupSessionEvenWithBothCookies() throws Exception {
        when(authService.sessionEmail(NEW_TOKEN)).thenReturn(Optional.of(EMAIL));
        mvc.perform(get(REQUESTS).cookie(new Cookie("platform_session", PREVIOUS_TOKEN),
                        new Cookie(SESSION_COOKIE, NEW_TOKEN)))
                .andExpect(status().isOk())
                .andExpect(content().string(EMAIL));
        verifyNoInteractions(platformAuth);
    }

    @Test
    void missingOrRevokedSetupSessionCannotListRequests() throws Exception {
        mvc.perform(get(REQUESTS)).andExpect(status().isUnauthorized());
        mvc.perform(get(REQUESTS).cookie(new Cookie("platform_session", NEW_TOKEN)))
                .andExpect(status().isUnauthorized());
        when(authService.sessionEmail(PREVIOUS_TOKEN)).thenReturn(Optional.empty());
        mvc.perform(get(REQUESTS).cookie(new Cookie(SESSION_COOKIE, PREVIOUS_TOKEN)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        verifyNoInteractions(platformAuth);
    }

    @ParameterizedTest
    @ValueSource(strings = {REQUESTS, REQUESTS + "/42/reply"})
    void writesRequireBothCsrfAndAVerifiedSetupSession(String path) throws Exception {
        when(authService.sessionEmail(NEW_TOKEN)).thenReturn(Optional.of(EMAIL));
        var cookie = new Cookie(SESSION_COOKIE, NEW_TOKEN);
        mvc.perform(post(path).cookie(cookie)).andExpect(status().isForbidden());
        mvc.perform(csrfPost(path)).andExpect(status().isUnauthorized());
        mvc.perform(csrfPost(path).cookie(cookie).param("email", "other@example.edu"))
                .andExpect(status().isOk())
                .andExpect(content().string(EMAIL));
    }

    private MockHttpServletRequestBuilder postWithCsrf(String path) throws Exception {
        return csrfPost(BASE_PATH + path);
    }

    private MockHttpServletRequestBuilder csrfPost(String path) throws Exception {
        var response = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        String token = objectMapper.readTree(response.getContentAsString()).get("token").asString();

        return post(path)
                .cookie(Objects.requireNonNull(response.getCookie("XSRF-TOKEN")))
                .header("X-XSRF-TOKEN", token)
                .with(request -> {
                    request.setRemoteAddr(CLIENT_IP);
                    return request;
                });
    }
}
