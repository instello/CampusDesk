package in.campus.desk.backend.module.auth;

import in.campus.desk.backend.notifications.Mailer;
import org.springframework.stereotype.Component;

@Component
public class AuthMailer {
    private final Mailer mailer;

    public AuthMailer(Mailer mailer) {
        this.mailer = mailer;
    }

    public void sendOneTimeCodeEmail(String to, String code) {
        String body = """
                Your CampusDesk sign-in code is %s. It expires in 10 minutes.

                If you didn't request this code, you can ignore this email.

                Thank you,
                CampusDesk
                """.formatted(code);

        mailer.sendSimpleEmail(to, "Your CampusDesk sign-in code", body);
    }
}
