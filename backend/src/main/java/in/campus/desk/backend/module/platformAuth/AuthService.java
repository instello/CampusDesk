package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.module.auth.EmailAuthService;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.Optional;

import static in.campus.desk.backend.module.auth.AuthScope.PLATFORM;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final PlatformAdminRepository admins;
    private final EmailAuthService auth;

    void requestCode(String email, String address) {
        auth.requestCode(PLATFORM, email, address, this::accessVersion);
    }

    String verify(String email, String code, String address, @Nullable String previousToken) {
        return auth.verify(PLATFORM, email, code, address, previousToken, this::accessVersion);
    }

    Optional<String> sessionEmail(@Nullable String token) {
        return auth.sessionEmail(PLATFORM, token, this::accessVersion);
    }

    void signOut(@Nullable String token) {
        auth.signOut(PLATFORM, token);
    }

    private Optional<Long> accessVersion(String email) {
        return admins.findById(email).filter(PlatformAdmin::isActive).map(PlatformAdmin::getVersion);
    }
}
