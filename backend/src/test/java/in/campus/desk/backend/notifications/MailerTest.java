package in.campus.desk.backend.notifications;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class MailerTest {
    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final Mailer mailer = new Mailer(sender, "from@example.edu");

    @Test
    void handlesDeliveryFailureWithoutPropagatingIt() {
        var message = new SimpleMailMessage();
        message.setFrom("from@example.edu");
        message.setTo("admin@example.edu");
        message.setSubject("Subject");
        message.setText("Body");
        doThrow(new MailSendException("SMTP unavailable")).when(sender).send(message);

        mailer.sendSimpleEmail("admin@example.edu", "Subject", "Body");

        verify(sender).send(message);
    }

    @Test
    void fullQueueSkipsDeliveryWithoutRunningOnCallerThread() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(Mailer.class, () -> mailer);
            context.register(MailConfig.class);
            context.refresh();

            var executor = context.getBean("mailExecutor", ThreadPoolTaskExecutor.class);
            var worker = new CountDownLatch(1);
            executor.execute(() -> {
                try {
                    worker.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            try {
                var asyncMailer = context.getBean(Mailer.class);
                for (int i = 0; i < 33; i++) {
                    asyncMailer.sendSimpleEmail("admin@example.edu", "Subject", "Body");
                }
                assertThat(executor.getQueueSize()).isEqualTo(32);
                verifyNoInteractions(sender);
            } finally {
                worker.countDown();
            }
        }
    }
}
