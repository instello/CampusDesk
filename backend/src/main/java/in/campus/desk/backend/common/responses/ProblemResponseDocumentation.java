package in.campus.desk.backend.common.responses;

import in.campus.desk.backend.module.auth.SessionCookies;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem.HttpMethod;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocAnnotationsUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

@Configuration(proxyBeanMethods = false)
class ProblemResponseDocumentation {

    @Bean
    OpenApiCustomizer problemResponses() {
        return api -> {
            if (api.getComponents() == null) {
                api.setComponents(new Components());
            }
            Components components = api.getComponents();
            components.addSecuritySchemes(SessionCookies.WORKSPACE, cookie(SessionCookies.WORKSPACE));
            components.addSecuritySchemes(SessionCookies.PLATFORM, cookie(SessionCookies.PLATFORM));
            components.addSecuritySchemes(SessionCookies.CAMPUS_SETUP, cookie(SessionCookies.CAMPUS_SETUP));

            Schema<?> general = SpringDocAnnotationsUtils.extractSchema(
                    components, ProblemResponse.class, null, null, api.getSpecVersion());
            Schema<?> validation = SpringDocAnnotationsUtils.extractSchema(
                    components, ValidationProblemResponse.class, null, null, api.getSpecVersion());

            components.addResponses("GeneralProblem", problem("The request failed. See the error code and detail.", general));
            components.addResponses("BadRequestProblem", problem(
                    "The request body is malformed or contains invalid fields.",
                    new ComposedSchema().addOneOfItem(general).addOneOfItem(validation)));
            components.addResponses("SessionProblem", problem(
                    "The required session cookie is missing, invalid, expired or revoked.", general));
            components.addResponses("SignInCodeProblem", problem(
                    "The sign-in code is incorrect, expired or already used.", general));
            components.addResponses("ForbiddenProblem", problem(
                    "The CSRF token is missing or invalid, or the caller lacks permission.", general));
            components.addResponses("UnsupportedMediaTypeProblem", problem(
                    "The request Content-Type is unsupported. Send the body as application/json.", general));
            components.addResponses("RateLimitProblem", problem(
                    "Too many sign-in attempts for this email or IP address. Try again later.", general));
            components.addResponses("InternalServerProblem", problem(
                    "An unexpected server error prevented the request from completing.", general));

            api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach(
                    (method, operation) -> documentErrors(path, method, operation)));
        };
    }

    private static void documentErrors(String path, HttpMethod method, Operation operation) {
        ApiResponses responses = operation.getResponses();
        if (operation.getRequestBody() != null) {
            include(responses, "400", "BadRequestProblem");
            include(responses, "415", "UnsupportedMediaTypeProblem");
        }
        if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()) {
            include(responses, "401", "SessionProblem");
        }
        if (path.startsWith("/api/platform/campus-access/") || method == HttpMethod.POST || method == HttpMethod.PUT
                || method == HttpMethod.PATCH || method == HttpMethod.DELETE) {
            include(responses, "403", "ForbiddenProblem");
        }
        if (method == HttpMethod.POST && (path.endsWith("/auth/code") || path.endsWith("/auth/verify"))) {
            include(responses, "429", "RateLimitProblem");
            if (path.endsWith("/auth/verify")) {
                include(responses, "401", "SignInCodeProblem");
            }
        }
        include(responses, "500", "InternalServerProblem");
    }

    private static void include(ApiResponses responses, String status, String component) {
        responses.putIfAbsent(status, new ApiResponse().$ref("#/components/responses/" + component));
    }

    private static SecurityScheme cookie(String name) {
        return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.COOKIE).name(name);
    }

    private static ApiResponse problem(String description, Schema<?> schema) {
        return new ApiResponse().description(description).content(new Content().addMediaType(
                APPLICATION_PROBLEM_JSON_VALUE, new MediaType().schema(schema)));
    }
}
