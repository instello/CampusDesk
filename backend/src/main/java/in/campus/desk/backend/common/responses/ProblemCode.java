package in.campus.desk.backend.common.responses;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Public codes for general API errors. Register a new code here before passing it to
 * {@link ApiProblemException} so it is included in OpenAPI and the generated client.
 * Field validation uses the reserved code in {@link ValidationProblemResponse}.
 */
public enum ProblemCode {
    BAD_REQUEST,
    UNAUTHORIZED,
    FORBIDDEN,
    RESOURCE_NOT_FOUND,
    METHOD_NOT_ALLOWED,
    NOT_ACCEPTABLE,
    CONFLICT,
    CONTENT_TOO_LARGE,
    UNSUPPORTED_MEDIA_TYPE,
    TOO_MANY_REQUESTS,
    INTERNAL_SERVER_ERROR,
    NOT_IMPLEMENTED,
    SERVICE_UNAVAILABLE,
    HTTP_ERROR;

    private static final Map<String, ProblemCode> BY_NAME = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(ProblemCode::name, Function.identity()));

    public static ProblemCode resolve(HttpStatusCode status, @Nullable String customCode) {
        ProblemCode registeredCode = customCode == null ? null : BY_NAME.get(customCode);
        if (registeredCode != null) {
            return registeredCode;
        }

        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        if (knownStatus == HttpStatus.NOT_FOUND) {
            return RESOURCE_NOT_FOUND;
        }
        return knownStatus == null ? HTTP_ERROR : BY_NAME.getOrDefault(knownStatus.name(), HTTP_ERROR);
    }
}
