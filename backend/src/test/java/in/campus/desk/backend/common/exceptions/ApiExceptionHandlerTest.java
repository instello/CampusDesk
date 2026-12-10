package in.campus.desk.backend.common.exceptions;

import in.campus.desk.backend.common.responses.ProblemCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ApiExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void preservesFrameworkStatusAndHeaders() throws Exception {
        mvc.perform(get("/example?email=private").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, "POST"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Method Not Allowed"))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").value("/example"))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.errors").doesNotHaveJsonPath());
    }

    @Test
    void returnsGeneralProblemForMalformedJson() throws Exception {
        mvc.perform(post("/example").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errors").doesNotHaveJsonPath());
    }

    @Test
    void returnsFieldViolationsForInvalidBody() throws Exception {
        mvc.perform(post("/example").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].target").value("email"))
                .andExpect(jsonPath("$.errors[0].type").value("NotBlank"))
                .andExpect(jsonPath("$.errors[0].message").value("Email is required."));
    }

    @Test
    void serializesExplicitProblemCodeAndMessage() throws Exception {
        mvc.perform(get("/explicit-problem"))
                .andExpect(status().is(422))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.detail").value("This request could not be processed."))
                .andExpect(jsonPath("$.errors").doesNotHaveJsonPath());
    }

    @Test
    void reservesValidationCodeForValidationResponses() throws Exception {
        mvc.perform(get("/reserved-code"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errors").doesNotHaveJsonPath());
    }

    @Test
    void usesFiniteFallbackCodeForUnregisteredHttpStatus() throws Exception {
        mvc.perform(get("/unregistered-status"))
                .andExpect(status().is(499))
                .andExpect(jsonPath("$.status").value(499))
                .andExpect(jsonPath("$.code").value("HTTP_ERROR"));
    }

    @Test
    void usesFallbackCodeForHttpStatusWithoutDedicatedCode() throws Exception {
        mvc.perform(get("/unmapped-status"))
                .andExpect(status().is(410))
                .andExpect(jsonPath("$.status").value(410))
                .andExpect(jsonPath("$.code").value("HTTP_ERROR"));
    }

    @Test
    void returnsSafeDetailForUnexpectedFailure() throws Exception {
        mvc.perform(get("/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.errors").doesNotHaveJsonPath());
    }

    @RestController
    static class TestController {

        @PostMapping("/example")
        void create(@Valid @RequestBody Example body) {
        }

        @GetMapping("/failure")
        void fail() {
            throw new IllegalStateException("Internal failure");
        }

        @GetMapping("/reserved-code")
        void useReservedCode() {
            var problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
            problem.setProperty("code", "VALIDATION_ERROR");
            throw new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
        }

        @GetMapping("/explicit-problem")
        void explicitProblem() {
            throw new ApiProblemException(HttpStatus.UNPROCESSABLE_CONTENT, ProblemCode.BAD_REQUEST,
                    "This request could not be processed.");
        }

        @GetMapping("/unregistered-status")
        void useUnregisteredStatus() {
            throw new ErrorResponseException(HttpStatusCode.valueOf(499));
        }

        @GetMapping("/unmapped-status")
        void useUnmappedStatus() {
            throw new ResponseStatusException(HttpStatus.GONE);
        }
    }

    record Example(@NotBlank(message = "Email is required.") String email) {
    }
}
