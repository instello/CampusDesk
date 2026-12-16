package in.campus.desk.backend.notifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class Mailer {
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);

    private final JavaMailSender mailSender;
    private final String from;

    Mailer(JavaMailSender mailSender, @Value("${campusdesk.platform.mail-from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Async("mailExecutor")
    public void sendSimpleEmail(String to, String subject, String text) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);

        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.warn("Email delivery failed ({})", e.getClass().getSimpleName());
        }
    }
}
