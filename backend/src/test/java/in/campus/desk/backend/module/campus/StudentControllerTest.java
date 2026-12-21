package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.auth.*;
import in.campus.desk.backend.module.campus.entity.*;
import in.campus.desk.backend.module.campus.repository.*;
import in.campus.desk.backend.testcontainers.PostgresTestConfiguration;
import in.campus.desk.backend.testcontainers.RedisTestConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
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
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "campusdesk.platform.otp-secret=test-only-secret-for-email-codes-12345"})
@AutoConfigureMockMvc
@Import({PostgresTestConfiguration.class, RedisTestConfiguration.class})
class StudentControllerTest {
    @Autowired AuthService auth;
    @Autowired AccountRepository accounts;
    @Autowired CampusMemberRepository members;
    @Autowired CampusRepository campuses;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean AuthMailer codes;

    @Test
    void managementRequiresActiveAdminAccessToTheTargetCampus() throws Exception {
        String email = "local-admin@example.edu";
        var admin = login(email);
        campus("home", email);
        String owner = "remote-admin@example.edu";
        var remote = login(owner);
        var target = campus("remote", owner);
        String path = "/api/campuses/remote/students";
        var input = student("R01", "remote-student@example.edu");
        var response = mvc.perform(write(post(path), remote, input)).andExpect(status().isCreated())
                .andReturn().getResponse();
        var id = mapper.readTree(response.getContentAsString()).get("id").asString();

        var membership = members.findByCampusIdAndAccountEmailAddressAndActiveTrue(target.getId(), owner).orElseThrow();
        membership.setActive(false);
        members.saveAndFlush(membership);
        for (var session : java.util.List.of(admin, remote)) {
            mvc.perform(get(path).cookie(session)).andExpect(status().isForbidden());
            mvc.perform(write(post(path), session, input)).andExpect(status().isForbidden());
            mvc.perform(write(patch(path + "/" + id), session, Map.of("active", false)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/campuses/missing/students").cookie(admin)).andExpect(status().isNotFound());
        assertThat(members.findByCampusIdAndAccountEmailAddressAndActiveTrue(target.getId(),
                "remote-student@example.edu")).isPresent();
    }

    @Test
    void databaseRejectsNonStudentMemberships() throws Exception {
        String owner = "role-admin@example.edu";
        var admin = login(owner);
        var target = campus("roles", owner);
        mvc.perform(write(post("/api/campuses/roles/students"), admin, student("R02", "role@example.edu")))
                .andExpect(status().isCreated());
        var member = members.findByCampusIdAndAccountEmailAddressAndActiveTrue(target.getId(), owner).orElseThrow();
        assertThatThrownBy(() -> jdbc.update("update students set member_id = ? where campus_id = ?",
                member.getId(), target.getId())).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "update students set member_id = ?, member_role = 'CAMPUS_ADMIN' where campus_id = ?",
                member.getId(), target.getId())).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "update campus_members set role = 'STAFF' where campus_id = ? and role = 'STUDENT'",
                target.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void immediateSignInAndCampusScopedDeactivation() throws Exception {
        var admin = login("owner@example.edu");
        var north = campus("north", "owner@example.edu");
        campus("south", "owner@example.edu");
        String path = "/api/campuses/north/students";
        String other = "/api/campuses/south/students";
        String email = "asha@example.edu";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        var response = mvc.perform(write(post(path), admin, student(" CS01 ", " Asha@Example.edu ")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.usn").value("CS01")).andExpect(jsonPath("$.email").value(email))
                .andReturn().getResponse();
        var id = mapper.readTree(response.getContentAsString()).get("id").asString();
        var account = accounts.findByEmailAddress(email).orElseThrow();
        assertThat(account.getEmailVerifiedAt()).isNull();
        var session = login(email);
        assertThat(accounts.findByEmailAddress(email).orElseThrow().getEmailVerifiedAt()).isNotNull();
        mvc.perform(get("/api/campuses/north").cookie(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"));
        mvc.perform(get(path).cookie(session)).andExpect(status().isForbidden());
        mvc.perform(write(post(path), session, student("CS02", "another@example.edu")))
                .andExpect(status().isForbidden());
        mvc.perform(write(post(other), admin, student("CS01", email))).andExpect(status().isCreated());
        assertThat(members.findByAccountIdAndActiveTrue(account.getId())).hasSize(2);
        var disable = Map.of("active", false);
        mvc.perform(write(patch(other + "/" + id), admin, disable)).andExpect(status().isNotFound());
        mvc.perform(write(patch(path + "/" + id), session, disable)).andExpect(status().isForbidden());
        mvc.perform(write(patch(path + "/" + id), admin, Map.of("active", true))).andExpect(status().isBadRequest());
        mvc.perform(write(patch(path + "/" + id), admin, disable)).andExpect(status().isNoContent());
        mvc.perform(get("/api/campuses/north").cookie(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/campuses/south").cookie(session)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/session").cookie(session)).andExpect(jsonPath("$.memberships.length()").value(1));
        mvc.perform(get("/api/campuses/" + north.getId() + "/students?status=INACTIVE").cookie(admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));
        mvc.perform(get(path + "?status=ACTIVE").cookie(admin)).andExpect(jsonPath("$.total").value(0));
        mvc.perform(write(post("/api/auth/sign-out"), session, Map.of())).andExpect(status().isNoContent());
        mvc.perform(get("/api/campuses/south").cookie(session)).andExpect(status().isUnauthorized());
        var returning = login(email);
        mvc.perform(get("/api/campuses/north").cookie(returning)).andExpect(status().isForbidden());
        mvc.perform(get("/api/campuses/south").cookie(returning)).andExpect(status().isOk());
        mvc.perform(write(post(path), admin, student("CS02", email))).andExpect(status().isConflict());
    }

    @Test
    void concurrentCreationAndConflictsLeaveNoPartialRecords() throws Exception {
        String owner = "admin@example.edu";
        var admin = login(owner);
        campus("west", owner);
        String path = "/api/campuses/west/students";
        mvc.perform(write(post(path), admin, student(" ", "invalid"))).andExpect(status().isBadRequest());
        mvc.perform(write(post(path), admin, student("CS01", owner))).andExpect(status().isConflict());
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> submit = () -> {
                var request = write(post(path), admin, student("CS01", "same@example.edu"));
                barrier.await(5, TimeUnit.SECONDS);
                return mvc.perform(request).andReturn().getResponse().getStatus();
            };
            var first = pool.submit(submit);
            var second = pool.submit(submit);
            assertThat(java.util.List.of(first.get(), second.get())).containsExactlyInAnyOrder(201, 409);
        }
        mvc.perform(write(post(path), admin, student("cs01", "unused@example.edu"))).andExpect(status().isConflict());
        assertThat(accounts.findByEmailAddress("unused@example.edu")).isEmpty();
        mvc.perform(get(path).cookie(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
    }

    private Map<String, String> student(String usn, String email) {
        return Map.of("usn", usn, "email", email, "fullName", "Asha Rao");
    }

    private Campus campus(String slug, String owner) {
        var campus = campuses.save(Campus.builder().slug(slug).name(slug).campusKey(slug)
                .officialWebsite("https://example.edu").location("City").build());
        members.saveAndFlush(CampusMember.builder().campus(campus).account(accounts.findByEmailAddress(owner).orElseThrow())
                .role(CampusMember.Role.CAMPUS_ADMIN).build());
        return campus;
    }

    private Cookie login(String email) {
        auth.requestCode(email);
        var code = ArgumentCaptor.forClass(String.class);
        verify(codes, atLeastOnce()).sendOneTimeCodeEmail(eq(email), code.capture());
        return new Cookie("session", auth.verify(email, code.getValue(), null));
    }

    private MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder request, Cookie session, Object body)
            throws Exception {
        var csrf = mvc.perform(get("/api/csrf")).andReturn().getResponse();
        return request.cookie(session, csrf.getCookie("XSRF-TOKEN"))
                .header("X-XSRF-TOKEN", mapper.readTree(csrf.getContentAsString()).get("token").asString())
                .contentType("application/json").content(mapper.writeValueAsBytes(body));
    }
}
