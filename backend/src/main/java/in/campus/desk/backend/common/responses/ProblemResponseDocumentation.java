package in.campus.desk.backend.common.responses;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocAnnotationsUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

/** Registers reusable responses. Spring doc derives the schemas from the Java records. */
@Configuration(proxyBeanMethods = false)
class ProblemResponseDocumentation {

    @Bean
    OpenApiCustomizer problemResponses() {
        return api -> {
            if (api.getComponents() == null) {
                api.setComponents(new Components());
            }

            Components components = api.getComponents();
            Schema<?> general = SpringDocAnnotationsUtils.extractSchema(
                    components, ProblemResponse.class, null, null, api.getSpecVersion());
            Schema<?> validation = SpringDocAnnotationsUtils.extractSchema(
                    components, ValidationProblemResponse.class, null, null, api.getSpecVersion());

            components.addResponses("GeneralProblem", problem("A general API error.", general));
            components.addResponses("BadRequestProblem", problem(
                    "The request is malformed or contains invalid fields.",
                    new ComposedSchema().addOneOfItem(general).addOneOfItem(validation)));
        };
    }

    private ApiResponse problem(String description, Schema<?> schema) {
        return new ApiResponse().description(description).content(new Content().addMediaType(
                APPLICATION_PROBLEM_JSON_VALUE, new MediaType().schema(schema)));
    }
}
