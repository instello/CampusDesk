package in.campus.desk.backend.common.responses;

import in.campus.desk.backend.module.campus.repository.CampusAccountRepository;
import in.campus.desk.backend.module.platformAuth.PlatformAdminRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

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

    @MockitoBean
    private PlatformAdminRepository admins;

    @MockitoBean
    private CampusAccountRepository accounts;

    @Autowired
    private MockMvc mvc;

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
