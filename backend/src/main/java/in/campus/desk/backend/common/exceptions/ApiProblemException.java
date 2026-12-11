package in.campus.desk.backend.common.exceptions;

import in.campus.desk.backend.common.responses.ProblemCode;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

/** Raises a general API problem with a registered code and a client-facing message. */
public final class ApiProblemException extends ResponseStatusException {

    public ApiProblemException(HttpStatusCode status, ProblemCode code, String message) {
        super(status, message);
        getBody().setProperty("code", code.name());
    }
}
