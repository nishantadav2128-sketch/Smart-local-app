package com.smartlocalservice.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartlocalservice.notification.dto.NotificationPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Transactional emails via Resend HTTP API or JavaMailSender (lld.md §4.5). */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final String RESEND_ENDPOINT = "https://api.resend.com/emails";
    private static final String DEFAULT_FROM = "no-reply@smartlocal.app";

    private final JavaMailSender mailSender;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String fromAddress;
    private final String provider;
    private final String resendApiKey;

    public MailService(JavaMailSender mailSender,
                       ObjectMapper objectMapper,
                       @Value("${spring.mail.username:}") String configuredFrom,
                       @Value("${app.email.provider:}") String provider,
                       @Value("${app.mail.from:}") String mailFrom,
                       @Value("${resend.api-key:}") String resendApiKey) {
        this.mailSender = mailSender;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.provider = normalize(provider);
        this.resendApiKey = normalize(resendApiKey);
        String preferredFrom = isBlank(mailFrom) ? configuredFrom : mailFrom;
        this.fromAddress = isBlank(preferredFrom) ? DEFAULT_FROM : preferredFrom.trim();
    }

    public void send(NotificationPayload payload) {
        try {
            if (useResend()) {
                sendViaResend(payload);
            } else {
                sendViaSmtp(payload);
            }
        } catch (Exception e) {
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

    private boolean useResend() {
        if ("smtp".equals(provider)) {
            return false;
        }
        if ("resend".equals(provider)) {
            return true;
        }
        return provider.isEmpty() && !resendApiKey.isEmpty();
    }

    private void sendViaResend(NotificationPayload payload) throws Exception {
        if (resendApiKey.isEmpty()) {
            throw new IllegalStateException("RESEND_API_KEY is required for Resend email delivery");
        }
        String json = objectMapper.writeValueAsString(Map.of(
                "from", fromAddress,
                "to", payload.to(),
                "subject", payload.subject(),
                "text", payload.body()
        ));
        HttpRequest request = HttpRequest.newBuilder(URI.create(RESEND_ENDPOINT))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + resendApiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Resend returned " + response.statusCode() + ": " + response.body());
        }
    }

    private void sendViaSmtp(NotificationPayload payload) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(payload.to());
        message.setSubject(payload.subject());
        message.setText(payload.body());
        mailSender.send(message);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalize(String value) {
        return isBlank(value) ? "" : value.trim();
    }
}
