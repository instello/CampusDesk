package in.campus.desk.backend.common.responses;

import in.campus.desk.backend.module.auth.AccountRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccessClarificationRepository;
import in.campus.desk.backend.module.campus.repository.CampusAccessRequestRepository;
import in.campus.desk.backend.module.campus.service.CampusReviewService;
import in.campus.desk.backend.module.campus.service.StudentService;
import in.campus.desk.backend.module.campus.service.WorkspaceService;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class ProblemOpenApiTest {
    @MockitoBean private in.campus.desk.backend.module.ticket.TicketService tickets;
    @MockitoBean private in.campus.desk.backend.module.ticket.TicketRepository ticketRepository;
    @MockitoBean
    private StudentService studentService;

    @MockitoBean
    private WorkspaceService workspace;

    @MockitoBean
    private in.campus.desk.backend.module.campus.repository.CampusMemberRepository members;

    @MockitoBean
    private PlatformAdminRepository admins;

    @MockitoBean
    private CampusReviewService review;

    @MockitoBean
    private AccountRepository accounts;

    @MockitoBean
    private CampusAccessRequestRepository requests;

    @MockitoBean
    private CampusAccessClarificationRepository clarifications;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void describesEveryResponseAndOnlyAppliesRelevantErrors() throws Exception {
        var response = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse();
        var document = mapper.readTree(response.getContentAsByteArray());
        var paths = document.get("paths");
        for (var path : paths.properties()) {
            for (var operation : path.getValue().properties()) {
                if (!operation.getValue().has("responses")) {
                    continue;
                }
                var responses = operation.getValue().get("responses");
                for (var entry : responses.properties()) {
                    var definition = entry.getValue();
                    if (definition.has("$ref")) {
                        definition = document.at(definition.get("$ref").asString().substring(1));
                    }
                    assertThat(definition.path("description").asString(""))
                            .as("%s %s %s", operation.getKey(), path.getKey(), entry.getKey())
                            .isNotBlank().isNotIn("OK", "No Content", "Accepted", "Created");
                    if (entry.getKey().equals("204")) {
                        assertThat(definition.has("content")).isFalse();
                    }
                }
            }
        }
        for (String base : new String[]{"/api/auth"}) {
            var code = paths.get(base + "/code").at("/post/responses");
            var verify = paths.get(base + "/verify").at("/post/responses");
            var logout = paths.get(base + "/sign-out").at("/post/responses");
            String success = "202";
            assertThat(code.propertyNames()).containsExactlyInAnyOrder(success, "400", "403", "415", "500");
            assertThat(verify.propertyNames()).containsExactlyInAnyOrder("204", "400", "401", "403", "415", "500");
            assertThat(verify.at("/401/$ref").asString()).endsWith("/SignInCodeProblem");
            assertThat(logout.propertyNames()).containsExactlyInAnyOrder("204", "403", "500");
        }
        assertThat(paths.get("/api/csrf").at("/get/responses").propertyNames()).containsExactlyInAnyOrder("200", "500");
        for (String path : new String[]{"/api/auth/session", "/api/campus-access/requests"}) {
            var responses = paths.get(path).at("/get/responses");
            assertThat(responses.propertyNames()).containsExactlyInAnyOrder("200", "401", "500");
            assertThat(responses.at("/401/$ref").asString()).endsWith("/SessionProblem");
        }
    }

    @Test
    void publishesOneCsrfEndpointWithoutClientParameters() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/csrf'].get.operationId").value("csrf"))
                .andExpect(jsonPath("$.paths['/api/csrf'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/platform/auth/csrf']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/campus-access/auth/csrf']").doesNotExist());
    }

    @Test
    void campusRequestsDoNotExposeThePrincipalAsAClientParameter() throws Exception {
        String path = "$.paths['/api/campus-access/requests']";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path + ".get.parameters").doesNotExist())
                .andExpect(jsonPath(path + ".post.parameters").doesNotExist())
                .andExpect(jsonPath(path + ".get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/CampusAccessRequestList"));
    }

    @Test
    void documentsClarificationReplyAndItsDomainErrors() throws Exception {
        String operation = "$.paths['/api/campus-access/requests/{request}/reply'].post";
        String responses = operation + ".responses";
        String problem = ".content['application/problem+json'].schema['$ref']";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(operation + ".parameters[*].name", contains("request")))
                .andExpect(jsonPath(operation + ".parameters[0].schema.format").value("uuid"))
                .andExpect(jsonPath(responses + "['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/CampusAccessRequestResponse"))
                .andExpect(jsonPath(responses + "['404']" + problem).value("#/components/schemas/ProblemResponse"))
                .andExpect(jsonPath(responses + "['409']" + problem).value("#/components/schemas/ProblemResponse"));
    }

    @Test
    void documentsBothCampusSubmissionOutcomes() throws Exception {
        String responses = "$.paths['/api/campus-access/requests'].post.responses";
        String schema = ".content['application/json'].schema['$ref']";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(responses + "['201']" + schema).value("#/components/schemas/CampusAccessRequestResponse"))
                .andExpect(jsonPath(responses + "['200']" + schema).value("#/components/schemas/CampusAccessRequestResponse"))
                .andExpect(jsonPath(responses + "['400']['$ref']").value("#/components/responses/BadRequestProblem"))
                .andExpect(jsonPath(responses + "['401']['$ref']").value("#/components/responses/SessionProblem"));
    }

    @Test
    void publishesSeparateProblemSchemasAndReusableResponses() throws Exception {
        String general = "$.components.schemas.ProblemResponse";
        String validation = "$.components.schemas.ValidationProblemResponse";
        String responseSchema = "$.components.responses.%s.content['application/problem+json'].schema";

        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(general + ".properties.errors").doesNotHaveJsonPath())
                .andExpect(jsonPath(general + ".additionalProperties").value(false))
                .andExpect(jsonPath(general + ".properties.code.enum", hasItems(
                        "BAD_REQUEST", "RESOURCE_NOT_FOUND", "INTERNAL_SERVER_ERROR", "HTTP_ERROR")))
                .andExpect(jsonPath(general + ".properties.code.enum", not(hasItem("VALIDATION_ERROR"))))
                .andExpect(jsonPath(validation + ".properties.status.enum[0]").value(400))
                .andExpect(jsonPath(validation + ".properties.code.enum", contains("VALIDATION_ERROR")))
                .andExpect(jsonPath(validation + ".properties.errors.minItems").value(1))
                .andExpect(jsonPath(validation + ".required[?(@ == 'errors')]").isNotEmpty())
                .andExpect(jsonPath("$.components.schemas.Violation.required",
                        containsInAnyOrder("target", "type", "message")))
                .andExpect(jsonPath(responseSchema.formatted("GeneralProblem") + "['$ref']")
                        .value("#/components/schemas/ProblemResponse"))
                .andExpect(jsonPath(responseSchema.formatted("BadRequestProblem") + ".oneOf[*]['$ref']",
                        contains("#/components/schemas/ProblemResponse",
                                "#/components/schemas/ValidationProblemResponse")));
    }
}
