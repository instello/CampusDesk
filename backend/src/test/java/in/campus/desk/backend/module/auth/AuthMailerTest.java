package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.notifications.Mailer;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuthMailerTest {
    @Test
    void sendsSignInCodeToRequestedAddress() {
        var mailer = mock(Mailer.class);

        new AuthMailer(mailer).sendOneTimeCodeEmail("admin@example.edu", "012345");

        verify(mailer).sendSimpleEmail(eq("admin@example.edu"),
                eq("Your CampusDesk sign-in code"), contains("012345"));
    }
}
