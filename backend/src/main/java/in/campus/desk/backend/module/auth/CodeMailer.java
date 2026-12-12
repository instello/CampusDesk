package in.campus.desk.backend.module.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Component
class CodeMailer {
    private static final Logger log = LoggerFactory.getLogger(CodeMailer.class);

    private final JavaMailSender sender;
    private final String from;
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
            1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32));

    CodeMailer(JavaMailSender sender, @Value("${campusdesk.platform.mail-from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    void send(String email, String code) {
        try {
            executor.execute(() -> {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from);
                message.setTo(email);
                message.setSubject("Your CampusDesk platform sign-in code");
                message.setText("Your sign-in code is " + code + ". It expires in 10 minutes.");
                try {
                    sender.send(message);
                } catch (MailException exception) {
                    log.warn("Platform sign-in email delivery failed ({})", exception.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException exception) {
            log.warn("Platform sign-in mail queue is full or shutting down");
        }
    }

    @jakarta.annotation.PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
