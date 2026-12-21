package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.*;
import in.campus.desk.backend.module.campus.entity.*;
import in.campus.desk.backend.module.campus.repository.*;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import jakarta.servlet.http.Cookie;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "campusdesk.platform.otp-secret=test-only-secret-for-email-codes-12345"})
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
abstract class CampusApiTest {
    @Autowired AuthService auth;
    @Autowired AccountRepository accounts;
    @Autowired CampusMemberRepository members;
    @Autowired CampusRepository campuses;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean AuthMailer codes;

    Map<String, String> student(String usn, String email) {
        return Map.of("usn", usn, "email", email, "fullName", "Asha Rao");
    }

    Campus campus(String slug, String owner) {
        var campus = campuses.save(Campus.builder().slug(slug).name(slug).campusKey(slug)
                .officialWebsite("https://example.edu").location("City").build());
        members.saveAndFlush(CampusMember.builder().campus(campus).account(accounts.findByEmailAddress(owner).orElseThrow())
                .role(CampusMember.Role.CAMPUS_ADMIN).build());
        return campus;
    }

    Cookie login(String email) {
        auth.requestCode(email);
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes, atLeastOnce()).sendOneTimeCodeEmail(eq(email), code.capture());
        return new Cookie("session", auth.verify(email, code.getValue(), null));
    }

    MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder request, Cookie session, Object body)
            throws Exception {
        var csrf = mvc.perform(get("/api/csrf")).andReturn().getResponse();
        return request.cookie(session, csrf.getCookie("XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", mapper.readTree(csrf.getContentAsString()).get("token").asString())
                .contentType("application/json").content(mapper.writeValueAsBytes(body));
    }
}
