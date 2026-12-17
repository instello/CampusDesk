package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.module.auth.EmailAuthService;
import in.campus.desk.backend.module.auth.dto.CodeRequest;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class PlatformAdminSeed implements ApplicationRunner {
    private final PlatformAdminRepository admins;
    private final Validator validator;
    private final String email;
    private final String secret;

    PlatformAdminSeed(PlatformAdminRepository admins, Validator validator,
                      @Value("${campusdesk.platform.seed-email}") String email,
                      @Value("${campusdesk.platform.otp-secret}") String secret) {
        this.admins = admins;
        this.validator = validator;
        this.email = email;
        this.secret = secret;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank()) {
            return;
        }
        String normalized = EmailAuthService.normalize(email);
        if (!validator.validate(new CodeRequest(normalized)).isEmpty()) {
            throw new IllegalStateException("CAMPUSDESK_ADMIN_EMAIL must be a valid email address.");
        }
        if (secret.length() < 32) {
            throw new IllegalStateException("Set CAMPUSDESK_OTP_SECRET to a random secret of at least 32 characters.");
        }
        admins.provision(normalized);
    }
}
