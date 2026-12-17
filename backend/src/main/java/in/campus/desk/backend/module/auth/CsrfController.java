package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.module.auth.dto.CsrfResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CsrfController {
    static final String PATH = "/api/csrf";

    @Operation(summary = "Get a CSRF token", description = "Send the returned token as X-XSRF-TOKEN with the XSRF-TOKEN cookie.")
    @ApiResponse(responseCode = "200",
            description = "Returns the CSRF token and sets the XSRF-TOKEN cookie if needed.",
            useReturnTypeSchema = true)
    @GetMapping(PATH)
    CsrfResponse csrf(@Parameter(hidden = true) CsrfToken token) {
        return new CsrfResponse(token.getToken());
    }
}
