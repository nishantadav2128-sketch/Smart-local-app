package com.smartlocalservice.notification.service;

import com.smartlocalservice.notification.dto.NotificationPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Transactional emails via JavaMailSender (lld.md §4.5). */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public MailService(JavaMailSender mailSender,
                       @Value("${spring.mail.username:}") String configuredFrom) {
        this.mailSender = mailSender;
        // Blank SMTP username (Mailpit needs none) must not become an empty
        // From header — JavaMail throws "Could not parse mail".
        this.fromAddress = (configuredFrom == null || configuredFrom.isBlank())
                ? "no-reply@smartlocal.app"
                : configuredFrom;
    }

    public void send(NotificationPayload payload) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(payload.to());
            message.setSubject(payload.subject());
            message.setText(payload.body());
            mailSender.send(message);
        } catch (Exception e) {
            // Email delivery must never break the business flow (OTP is also
            // visible in Mailpit UI); log and continue.
            log.error("Failed to send email to {}: {}", payload.to(), e.getMessage());
        }
    }

    public void sendOtpEmail(String email, String code, String purposeLabel) {
        String subject = "Smart Local Service — your " + purposeLabel + " code";
        String body = """
                Hello,

                Your %s verification code is: %s

                This code expires in 10 minutes. If you did not request it, ignore this email.

                — Smart Local Service Application
                """.formatted(purposeLabel, code);
        send(new NotificationPayload(email, subject, body));
    }
}
