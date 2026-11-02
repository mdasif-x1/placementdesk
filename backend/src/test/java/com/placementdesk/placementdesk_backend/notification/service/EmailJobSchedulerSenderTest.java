package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.notification.config.NotificationMailProperties;
import com.placementdesk.placementdesk_backend.notification.entity.EmailJob;
import com.placementdesk.placementdesk_backend.notification.repository.EmailJobRepository;
import com.placementdesk.placementdesk_backend.shared.constant.EmailJobStatus;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailJobSchedulerSenderTest {

    @Mock
    private EmailJobRepository emailJobRepository;

    @Mock
    private EmailPayloadEncryptionService encryptionService;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender javaMailSender;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("EmailJobScheduler sends email with configured from-address")
    void schedulerSendsEmailWithConfiguredFrom() throws Exception {
        NotificationMailProperties mailProperties = new NotificationMailProperties("sender@placementdesk.test");
        EmailJobScheduler scheduler = new EmailJobScheduler(
            emailJobRepository,
            encryptionService,
            objectMapper,
            mailSenderProvider,
            mailProperties
        );

        when(mailSenderProvider.getIfAvailable()).thenReturn(javaMailSender);
        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);

        String payloadJson = "{\"to\":\"student@university.edu\",\"subject\":\"Password Reset\",\"message\":\"Click here\",\"resetLink\":\"https://example.com/reset\"}";
        when(encryptionService.decrypt("encrypted-payload")).thenReturn(payloadJson);

        EmailJob job = new EmailJob("PASSWORD_RESET", "student@university.edu", "encrypted-payload", Instant.now());

        scheduler.processJob(job);

        verify(javaMailSender).send(mimeMessage);
        assertEquals(EmailJobStatus.SENT, job.getStatus());
        verify(emailJobRepository, atLeastOnce()).save(job);
    }

    @Test
    @DisplayName("EmailJobScheduler fails job cleanly when from-address is missing")
    void schedulerFailsJobWhenFromMissing() {
        NotificationMailProperties emptyProperties = new NotificationMailProperties("");
        EmailJobScheduler scheduler = new EmailJobScheduler(
            emailJobRepository,
            encryptionService,
            objectMapper,
            mailSenderProvider,
            emptyProperties
        );

        when(mailSenderProvider.getIfAvailable()).thenReturn(javaMailSender);

        EmailJob job = new EmailJob("PASSWORD_RESET", "student@university.edu", "encrypted-payload", Instant.now());

        scheduler.processJob(job);

        assertEquals(EmailJobStatus.FAILED, job.getStatus());
        assertTrue(job.getLastError().contains("SPRING_MAIL_FROM"));
        verify(javaMailSender, never()).send(any(MimeMessage.class));
        verify(emailJobRepository, atLeastOnce()).save(job);
    }
}
