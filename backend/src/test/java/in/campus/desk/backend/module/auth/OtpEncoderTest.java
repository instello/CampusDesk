package in.campus.desk.backend.module.auth;

import static in.campus.desk.backend.module.auth.AuthScope.PLATFORM;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class OtpEncoderTest {
    @Test
    void keepsTheDigestFormatUsedByExistingCodesInRedis() {
        var encoder = new OtpEncoder("test-only-sign-in-secret-at-least-32-characters");

        assertThat(encoder.encode(PLATFORM, "admin@example.edu", 3, "012345"))
                .isEqualTo("441887949c53a3132d5fa3f529bd85f5686781bbbb3660b466425241134308c1");
    }

    @Test
    void rejectsSecretsShorterThan32Bytes() {
        var encoder = new OtpEncoder("a".repeat(31));

        assertThatIllegalStateException()
                .isThrownBy(() -> encoder.encode(PLATFORM, "admin@example.edu", 3, "012345"))
                .withMessageContaining("CAMPUSDESK_OTP_SECRET");
    }
}
