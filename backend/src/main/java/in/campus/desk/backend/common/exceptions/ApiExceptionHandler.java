package in.campus.desk.backend.common.exceptions;

import in.campus.desk.backend.common.responses.ProblemResponse;
import in.campus.desk.backend.common.responses.ValidationProblemResponse;
import in.campus.desk.backend.common.responses.ValidationProblemResponse.Violation;
import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Converts exceptions raised while Spring MVC handles a request into a shared JSON response.
 * Spring handles common cases such as malformed JSON and unsupported HTTP methods. This
 * advice supplies CampusDesk's response format and adds field-level validation feedback.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    // Spring raises this exception when an object such as a @Valid request body fails validation.
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        List<Violation> errors = exception.getFieldErrors().stream()
                .map(error -> violation(error.getField(), error, request.getLocale()))
                .toList();
        if (errors.isEmpty()) {
            return super.handleMethodArgumentNotValid(exception, headers, status, request);
        }
        return handleExceptionInternal(exception, validationProblem(errors, request), headers, status, request);
    }

    // Constraints on controller method parameters can also produce field or parameter errors.
    @Override
    protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (exception.isForReturnValue()) {
            // An invalid return value is a server error. The client cannot fix it.
            return super.handleHandlerMethodValidationException(exception, headers, status, request);
        }

        List<Violation> errors = exception.getParameterValidationResults().stream()
                .flatMap(result -> {
                    if (result instanceof ParameterErrors beanErrors) {
                        return beanErrors.getFieldErrors().stream()
                                .map(error -> violation(error.getField(), error, request.getLocale()));
                    }
                    var parameter = result.getMethodParameter();
                    String target = Objects.requireNonNullElse(parameter.getParameterName(),
                            "arg" + parameter.getParameterIndex());
                    return result.getResolvableErrors().stream()
                            .map(error -> violation(target, error, request.getLocale()));
                })
                .toList();
        if (errors.isEmpty()) {
            return super.handleHandlerMethodValidationException(exception, headers, status, request);
        }
        return handleExceptionInternal(exception, validationProblem(errors, request), headers, status, request);
    }

    // Catch exceptions without a more specific handler and honor any declared HTTP status.
    @ExceptionHandler(Exception.class)
    public @Nullable ResponseEntity<Object> handleUnexpectedException(Exception exception, WebRequest request) {
        ResponseStatus responseStatus = AnnotatedElementUtils.findMergedAnnotation(
                exception.getClass(), ResponseStatus.class);
        if (responseStatus != null) {
            ProblemDetail body = ProblemDetail.forStatusAndDetail(responseStatus.code(), responseStatus.reason());
            return handleExceptionInternal(exception, body, HttpHeaders.EMPTY, responseStatus.code(), request);
        }
        return handleExceptionInternal(exception, null, HttpHeaders.EMPTY,
                HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception exception, @Nullable Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (status.value() == 500) {
            // Keep the exception in the server logs and send a generic message to the client.
            logger.error("Unhandled API failure at " + requestPath(request), exception);
            body = ProblemDetail.forStatusAndDetail(status, "An unexpected error occurred.");
        }
        return super.handleExceptionInternal(exception, body, headers, status, request);
    }

    // Spring calls this hook when it has the body, headers, and status ready to send.
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            @Nullable Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (!(body instanceof ProblemResponse) && !(body instanceof ValidationProblemResponse)) {
            ProblemDetail detail = body instanceof ProblemDetail problem ? problem : ProblemDetail.forStatus(status);
            HttpStatus knownStatus = HttpStatus.resolve(status.value());
            String defaultCode = knownStatus == null ? "HTTP_" + status.value() : knownStatus.name();
            if (knownStatus == HttpStatus.NOT_FOUND) {
                defaultCode = "RESOURCE_NOT_FOUND";
            }
            String code = detail.getProperties() != null && detail.getProperties().get("code") instanceof String customCode
                    ? customCode : defaultCode;
            String title = Objects.requireNonNullElse(detail.getTitle(), "HTTP " + status.value());

            body = ProblemResponse.builder()
                    .title(title)
                    .status(status.value())
                    .detail(detail.getDetail() == null || detail.getDetail().isBlank()
                            ? title : detail.getDetail())
                    .instance(requestPath(request))
                    .code(code)
                    .build();
        }

        // Copy headers such as Allow on a 405 before setting the problem media type.
        HttpHeaders responseHeaders = new HttpHeaders(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return super.createResponseEntity(body, responseHeaders, status, request);
    }

    private ValidationProblemResponse validationProblem(List<Violation> errors, WebRequest request) {
        return ValidationProblemResponse.builder()
                .title("Validation failed")
                .status(HttpStatus.BAD_REQUEST.value())
                .detail("One or more fields are invalid or missing.")
                .instance(requestPath(request))
                .code("VALIDATION_ERROR")
                .errors(errors)
                .build();
    }

    private Violation violation(String target, MessageSourceResolvable error, Locale locale) {
        String[] codes = error.getCodes();
        // Spring lists codes from most specific to most general. The last one is the rule name.
        String type = codes == null || codes.length == 0 ? "Invalid" : codes[codes.length - 1];
        String message = Objects.requireNonNullElse(error.getDefaultMessage(), "Invalid value.");
        var messageSource = getMessageSource();
        if (messageSource != null && error.getDefaultMessage() != null) {
            message = messageSource.getMessage(error, locale);
        }
        return new Violation(target, type, message);
    }

    private String requestPath(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }
}
