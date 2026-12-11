package in.campus.desk.backend.user;

import in.campus.desk.backend.common.exceptions.ApiProblemException;
import in.campus.desk.backend.common.responses.ProblemCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/user")
@Tag(name="user", description = "Current user's actions")
public class UserController {

    @GetMapping("/me")
    @Operation(operationId = "get", description = "Get current logged user's information.")
    public ResponseEntity<String> get(){
        throw new ApiProblemException(
                HttpStatus.NOT_IMPLEMENTED, ProblemCode.NOT_IMPLEMENTED, "Method not implemented yet");
    }
}
