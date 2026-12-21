package in.campus.desk.backend.module.campus;

import in.campus.desk.backend.module.campus.entity.Campus;
import in.campus.desk.backend.module.campus.entity.CampusMember;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TicketControllerTest extends CampusApiTest {
    private String path;
    private Cookie admin;
    private Cookie reader;
    private Campus campus;
    private Campus other;
    private String owner;
    private String first;
    private String last;
    private String url;

    private String submit(Cookie student, String subject) throws Exception {
        var response = mvc.perform(write(post(path), student, Map.of("subject", subject, "description", " Details ")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.upvoteCount").value(0)).andReturn().getResponse();
        return mapper.readTree(response.getContentAsString()).get("id").asString();
    }

    @BeforeEach
    void prepareCampus() throws Exception {
        var suffix = UUID.randomUUID().toString();
        owner = "admin-" + suffix + "@example.edu";
        admin = login(owner);
        campus = campus("library-" + suffix, owner);
        other = campus("offsite-" + suffix, owner);
        path = "/api/campuses/" + campus.getSlug() + "/tickets";
        String email = "reader-" + suffix + "@example.edu";
        for (var slug : List.of(campus.getSlug(), other.getSlug())) {
            mvc.perform(write(post("/api/campuses/" + slug + "/students"), admin, student("001", email)))
                    .andExpect(status().isCreated());
        }
        reader = login(email);
        first = submit(reader, "Books");
        last = submit(reader, "WiFi");
        url = path + "/" + first;
    }

    @Test
    void studentTracksAnOpenTicketThroughResolution() throws Exception {
        String id = submit(reader, "  Projector  ");
        String detail = path + "/" + id;
        mvc.perform(get(detail).cookie(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("Projector"))
                .andExpect(jsonPath("$.description").value("Details"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.resolution").doesNotExist());

        mvc.perform(write(post(detail + "/resolve"), admin, Map.of("summary", "  Replaced cable  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolution.summary").value("Replaced cable"));
        mvc.perform(write(post(detail + "/resolve"), admin, Map.of("summary", "Second attempt")))
                .andExpect(status().isConflict());

        mvc.perform(get(detail).cookie(reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolution.summary").value("Replaced cable"))
                .andExpect(jsonPath("$.resolution.resolvedBy.role").value("CAMPUS_ADMIN"))
                .andExpect(jsonPath("$.resolution.resolvedAt").exists());
        mvc.perform(get(path + "?view=MINE&status=RESOLVED").cookie(reader))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id));
    }

    @Test
    void notificationsAreCampusScopedAndContainNoTicketData() throws Exception {
        mvc.perform(get(path + "/events")).andExpect(status().isUnauthorized());
        mvc.perform(get(path + "/events").cookie(login("outside-" + owner))).andExpect(status().isForbidden());
        var here = mvc.perform(get(path + "/events").cookie(reader))
                .andExpect(request().asyncStarted()).andExpect(header().string("Cache-Control",
                        org.hamcrest.Matchers.containsString("no-transform"))).andReturn();
        var elsewhere = mvc.perform(get("/api/campuses/" + other.getSlug() + "/tickets/events").cookie(reader))
                .andExpect(request().asyncStarted()).andReturn();
        try {
            mvc.perform(write(post(url + "/resolve"), admin, Map.of("summary", "New shelves")))
                    .andExpect(status().isOk());
            assertThat(here.getResponse().getContentAsString()).contains("data: refresh")
                    .doesNotContain("New shelves", first, owner);
            assertThat(elsewhere.getResponse().getContentAsString()).doesNotContain("data: refresh");
        } finally {
            here.getRequest().getAsyncContext().complete();
            elsewhere.getRequest().getAsyncContext().complete();
        }
    }

    @Test
    void equalCreationTimesUseDescendingIdsAndRejectDamagedCursors() throws Exception {
        jdbc.update("update tickets set created_at=now() where campus_id=?", campus.getId());
        var ids = List.of(first, last).stream().sorted(java.util.Comparator.reverseOrder()).toList();
        var response = mvc.perform(get(path + "?limit=1").cookie(reader))
                .andExpect(jsonPath("$.items[0].id").value(ids.getFirst())).andReturn().getResponse();
        String cursor = mapper.readTree(response.getContentAsString()).get("nextCursor").asString();
        String damaged = (cursor.startsWith("A") ? "B" : "A") + cursor.substring(1);
        mvc.perform(get(path).param("cursor", damaged).cookie(reader)).andExpect(status().isBadRequest());
        mvc.perform(get(path).param("cursor", cursor).cookie(reader))
                .andExpect(jsonPath("$.items[0].id").value(ids.getLast()))
                .andExpect(jsonPath("$.nextCursor").hasJsonPath())
                .andExpect(jsonPath("$.nextCursor").isEmpty());
    }

    @Test
    void rejectsCoercedTicketFields() throws Exception {
        for (Object invalid : List.of("true", 1, 0)) {
            mvc.perform(write(put(url + "/upvote"), reader, Map.of("upvoted", invalid)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(write(post(path), reader, Map.of("subject", 123, "description", true)))
                .andExpect(status().isBadRequest());
        mvc.perform(write(post(url + "/resolve"), admin, Map.of("summary", false)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).cookie(reader)).andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.upvoteCount").value(0));
    }

    @Test
    void anotherStudentsFeedAndVotesAreIndependent() throws Exception {
        String address = "another-" + owner;
        String base = "/api/campuses/" + campus.getId();
        mvc.perform(write(post(base + "/students"), admin, student("002", address))).andExpect(status().isCreated());
        var peer = login(address);
        mvc.perform(get(base + "/tickets?view=MINE").cookie(peer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(write(put(url + "/upvote"), reader, Map.of("upvoted", true))).andExpect(status().isOk());
        mvc.perform(get(path).cookie(peer)).andExpect(jsonPath("$.items[1].upvoteCount").value(1))
                .andExpect(jsonPath("$.items[1].upvotedByCurrentUser").value(false));
        mvc.perform(write(put(url + "/upvote"), peer, Map.of("upvoted", true)))
                .andExpect(jsonPath("$.upvoteCount").value(2));
        mvc.perform(write(put(url + "/upvote"), reader, Map.of("upvoted", false)))
                .andExpect(jsonPath("$.upvoteCount").value(1))
                .andExpect(jsonPath("$.upvotedByCurrentUser").value(false));
        mvc.perform(get(url).cookie(peer)).andExpect(jsonPath("$.upvotedByCurrentUser").value(true));
    }

    @Test
    void campusFeedAndPermissions() throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).cookie(login("outside@example.edu"))).andExpect(status().isForbidden());
        mvc.perform(write(post(path), admin, Map.of("subject", "Issue", "description", "Broken")))
                .andExpect(status().isForbidden());
        mvc.perform(write(post(path), reader, Map.of("subject", " ", "description", "Broken")))
                .andExpect(status().isBadRequest());
        String outside = "/api/campuses/" + other.getSlug() + "/tickets/" + first;
        mvc.perform(get(outside).cookie(reader)).andExpect(status().isNotFound());
        mvc.perform(write(put(outside + "/upvote"), reader, Map.of("upvoted", true))).andExpect(status().isNotFound());
        mvc.perform(write(post(outside + "/resolve"), admin, Map.of("summary", "Wrong campus")))
                .andExpect(status().isNotFound());
        jdbc.update("update campus_members set active=false where campus_id=? and role='STUDENT'", campus.getId());
        mvc.perform(get(url).cookie(reader)).andExpect(status().isForbidden());
        mvc.perform(get(path + "/events").cookie(reader)).andExpect(status().isForbidden());
        mvc.perform(write(put(url + "/upvote"), reader, Map.of("upvoted", true))).andExpect(status().isForbidden());
        mvc.perform(write(post(path), reader, Map.of("subject", "Issue", "description", "Broken")))
                .andExpect(status().isForbidden());
    }

    @Test
    void feedCursorsAreBoundToCampusViewerAndFilters() throws Exception {
        mvc.perform(get(path + "?limit=101").cookie(admin)).andExpect(status().isBadRequest());
        var page = mvc.perform(get(path + "?limit=1").cookie(reader)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(last)).andReturn().getResponse();
        var cursor = mapper.readTree(page.getContentAsString()).get("nextCursor").asString();
        mvc.perform(get(path).param("cursor", cursor).cookie(reader)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(first)).andExpect(jsonPath("$.nextCursor").isEmpty());
        mvc.perform(get(path).param("cursor", cursor).cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(path + "?view=MINE").param("cursor", cursor).cookie(reader)).andExpect(status().isBadRequest());
        mvc.perform(get(path + "?status=OPEN").param("cursor", cursor).cookie(reader)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/campuses/" + other.getSlug() + "/tickets").param("cursor", cursor).cookie(reader))
                .andExpect(status().isBadRequest());
    }

    @Test
    void upvotesAreIdempotentAndCampusLinksAreEnforced() throws Exception {
        mvc.perform(write(put(url + "/upvote"), admin, Map.of("upvoted", true))).andExpect(status().isForbidden());
        for (boolean vote : new boolean[]{true, true, false, false, true}) {
            mvc.perform(write(put(url + "/upvote"), reader, Map.of("upvoted", vote)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.upvoteCount").value(vote ? 1 : 0))
                    .andExpect(jsonPath("$.upvotedByCurrentUser").value(vote));
        }
        mvc.perform(get(url).cookie(admin)).andExpect(jsonPath("$.upvotedByCurrentUser").value(false))
                .andExpect(jsonPath("$.upvoteCount").value(1));
        mvc.perform(write(post(url + "/resolve"), reader, Map.of("summary", "done"))).andExpect(status().isForbidden());
        mvc.perform(write(post(url + "/resolve"), admin, Map.of("summary", " "))).andExpect(status().isBadRequest());
        assertThatThrownBy(() -> jdbc.update("insert into ticket_upvotes select * from ticket_upvotes where ticket_id=?",
                UUID.fromString(first))).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update tickets set status='RESOLVED' where campus_id=?", campus.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update tickets set campus_id=? where id=?", other.getId(),
                UUID.fromString(last))).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update ticket_upvotes set campus_id=? where ticket_id=?", other.getId(),
                UUID.fromString(first))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void concurrentResolutionPreservesTheWinningSummaryAndAdmin() throws Exception {
        String second = "second-" + owner;
        var secondSession = login(second);
        var secondMember = members.saveAndFlush(CampusMember.builder().campus(campus)
                .account(accounts.findByEmailAddress(second).orElseThrow()).role(CampusMember.Role.CAMPUS_ADMIN).build());
        var firstMember = members.findByCampusIdAndAccountEmailAddressAndActiveTrue(campus.getId(), owner).orElseThrow();
        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var attempts = java.util.stream.Stream.of("Restocked", "Replaced").map(summary -> executor.submit(() -> {
                var session = summary.equals("Restocked") ? admin : secondSession;
                var request = write(post(url + "/resolve"), session, Map.of("summary", summary));
                barrier.await(5, java.util.concurrent.TimeUnit.SECONDS);
                return mvc.perform(request).andReturn().getResponse().getStatus();
            })).toList();
            int one = attempts.getFirst().get();
            assertThat(List.of(one, attempts.getLast().get())).containsExactlyInAnyOrder(200, 409);
            assertThat(jdbc.queryForObject("select resolved_by_member_id from tickets where id=?", UUID.class,
                    UUID.fromString(first))).isEqualTo(one == 200 ? firstMember.getId() : secondMember.getId());
            mvc.perform(get(url).cookie(reader)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.resolution.summary").value(one == 200 ? "Restocked" : "Replaced"))
                    .andExpect(jsonPath("$.resolution.resolvedAt").exists())
                    .andExpect(jsonPath("$.resolution.resolvedBy.role").value("CAMPUS_ADMIN"))
                    .andExpect(jsonPath("$.description").value("Details"));
        }
        mvc.perform(write(put(url + "/upvote"), reader, Map.of("upvoted", true))).andExpect(status().isOk());
        mvc.perform(get(path + "?view=MINE&status=RESOLVED").cookie(reader))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].upvotedByCurrentUser").value(true));
    }
}
