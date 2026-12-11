package in.campus.desk.backend.common.responses;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Public codes for general problems. Field validation has its own reserved code. */
public enum ProblemCode {
    BAD_REQUEST,
    UNAUTHORIZED,
    PAYMENT_REQUIRED,
    FORBIDDEN,
    RESOURCE_NOT_FOUND,
    METHOD_NOT_ALLOWED,
    NOT_ACCEPTABLE,
    PROXY_AUTHENTICATION_REQUIRED,
    REQUEST_TIMEOUT,
    CONFLICT,
    GONE,
    LENGTH_REQUIRED,
    PRECONDITION_FAILED,
    CONTENT_TOO_LARGE,
    URI_TOO_LONG,
    UNSUPPORTED_MEDIA_TYPE,
    REQUESTED_RANGE_NOT_SATISFIABLE,
    EXPECTATION_FAILED,
    I_AM_A_TEAPOT,
    MISDIRECTED_REQUEST,
    UNPROCESSABLE_CONTENT,
    LOCKED,
    FAILED_DEPENDENCY,
    TOO_EARLY,
    UPGRADE_REQUIRED,
    PRECONDITION_REQUIRED,
    TOO_MANY_REQUESTS,
    REQUEST_HEADER_FIELDS_TOO_LARGE,
    UNAVAILABLE_FOR_LEGAL_REASONS,
    INTERNAL_SERVER_ERROR,
    NOT_IMPLEMENTED,
    BAD_GATEWAY,
    SERVICE_UNAVAILABLE,
    GATEWAY_TIMEOUT,
    HTTP_VERSION_NOT_SUPPORTED,
    VARIANT_ALSO_NEGOTIATES,
    INSUFFICIENT_STORAGE,
    LOOP_DETECTED,
    BANDWIDTH_LIMIT_EXCEEDED,
    NOT_EXTENDED,
    NETWORK_AUTHENTICATION_REQUIRED,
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
