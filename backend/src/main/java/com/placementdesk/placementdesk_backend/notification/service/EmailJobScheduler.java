package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.notification.config.NotificationMailProperties;
import com.placementdesk.placementdesk_backend.notification.entity.EmailJob;
import com.placementdesk.placementdesk_backend.notification.repository.EmailJobRepository;
import com.placementdesk.placementdesk_backend.shared.constant.EmailJobStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class EmailJobScheduler {

    private static final Logger log =
        LoggerFactory.getLogger(EmailJobScheduler.class);

    private static final int MAX_ATTEMPTS = 5;

    private final EmailJobRepository emailJobRepository;
    private final EmailPayloadEncryptionService encryptionService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationMailProperties mailProperties;

    public EmailJobScheduler(
        EmailJobRepository emailJobRepository,
        EmailPayloadEncryptionService encryptionService,
        ObjectMapper objectMapper,
        ObjectProvider<JavaMailSender> mailSenderProvider,
        NotificationMailProperties mailProperties) {
        this.emailJobRepository = emailJobRepository;
        this.encryptionService = encryptionService;
        this.objectMapper = objectMapper;
        this.mailSenderProvider = mailSenderProvider;
        this.mailProperties = mailProperties;
    }

    @Scheduled(
        fixedDelayString =
            "${PLACEMENTDESK_EMAIL_SCHEDULER_DELAY_MS:30000}"
    )
    public void processPendingJobs() {
        List<EmailJob> jobs =
            emailJobRepository
                .findTop50ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                    List.of(
                        EmailJobStatus.PENDING,
                        EmailJobStatus.FAILED
                    ),
                    Instant.now()
                );

        jobs.stream()
            .filter(job -> job.getAttempts() < MAX_ATTEMPTS)
            .forEach(this::processJob);
    }

    @Transactional
    protected void processJob(EmailJob job) {
        try {
            job.markProcessing();
            emailJobRepository.save(job);

            JavaMailSender mailSender =
                mailSenderProvider.getIfAvailable();

            if (mailSender == null) {
                throw new IllegalStateException(
                    "JavaMailSender is not configured"
                );
            }

            String fromAddress = mailProperties.requireValidFrom();

            String decryptedPayload =
                encryptionService.decrypt(
                    job.getEncryptedPayload()
                );

            JsonNode payload =
                objectMapper.readTree(decryptedPayload);

            var message = mailSender.createMimeMessage();

            MimeMessageHelper helper =
                new MimeMessageHelper(message, false, "UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(payload.get("to").asText());
            helper.setSubject(payload.get("subject").asText());

            String emailBody = buildEmailBody(payload);
            helper.setText(emailBody);

            mailSender.send(message);

            job.markSent();
            emailJobRepository.save(job);

        } catch (Exception exception) {
            Instant retryAt = Instant.now()
                .plus(5, ChronoUnit.MINUTES);

            job.markFailed(
                exception.getMessage(),
                retryAt
            );

            emailJobRepository.save(job);

            log.warn(
                "Email job {} failed on attempt {}",
                job.getId(),
                job.getAttempts(),
                exception
            );
        }
    }

    private String buildEmailBody(JsonNode payload) {
        String message = payload.path("message").asText("");

        String resetLink = payload.path("resetLink").asText("");

        if (resetLink.isBlank()) {
            return message;
        }

        return message
            + System.lineSeparator()
            + System.lineSeparator()
            + "Reset link:"
            + System.lineSeparator()
            + resetLink;
    }
}
