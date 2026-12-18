package in.campus.desk.backend.module.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class OtpEncoderTest {
    @Test
    void bindsDigestToPurposeVersionEmailAndCode() {
        var encoder = new OtpEncoder("test-only-sign-in-secret-at-least-32-characters");

        assertThat(encoder.encode("admin@example.edu", 3, "012345"))
                .isEqualTo("c8971454f77318b88107d475627a3bfc6a893b65f658e773f966d30c2995a47b");
    }

    @Test
    void rejectsSecretsShorterThan32Bytes() {
        var encoder = new OtpEncoder("a".repeat(31));

        assertThatIllegalStateException()
                .isThrownBy(() -> encoder.encode("admin@example.edu", 3, "012345"))
                .withMessageContaining("CAMPUSDESK_OTP_SECRET");
    }
}
