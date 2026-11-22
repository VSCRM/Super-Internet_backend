package net.superinternet.backend.service;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class SmtpPasswordResetMailerTest {
    private static void collectText(Part part, StringBuilder out) throws Exception {
        Object content = part.getContent();
        if (content instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++)
                collectText(multipart.getBodyPart(i), out);
        } else if (content instanceof String text) {
            out.append(text).append('\n');
        }
    }

    @Test
    void sendsHtmlAndPlainTextWithCodeAndExpiry() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage((Session) null);
        when(sender.createMimeMessage()).thenReturn(message);

        new SmtpPasswordResetMailer(sender, "no-reply@super-internet.local").sendCode("c1@gmail.com", "172034");

        verify(sender).send(message);
        StringBuilder text = new StringBuilder();
        collectText(message, text);
        assertThat(message.getSubject()).contains("код відновлення пароля");
        assertThat(text.toString()).contains("172034").contains("<strong class=\"code\"").contains("Нікому не повідомляйте цей код").doesNotContain("{{").containsPattern("до\\s+(<strong[^>]*>)?\\d{2}:\\d{2}");
    }
}
