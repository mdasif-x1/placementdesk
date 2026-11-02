package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.notification.config.NotificationMailProperties;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HandlersTest {

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender javaMailSender;

    @Mock
    private DriveDraftRepository driveRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final NotificationMailProperties mailProperties = new NotificationMailProperties("noreply@placementdesk.test");

    @Test
    @DisplayName("GenericEmailJobHandler should send mail when payload is valid, mailSender is present, and from is configured")
    void genericEmailHandlerShouldSendEmail() throws Exception {
        when(mailSenderProvider.getIfAvailable()).thenReturn(javaMailSender);
        MimeMessage mimeMessage = mock(MimeMessage.class);
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);

        GenericEmailJobHandler emailHandler = new GenericEmailJobHandler(mailSenderProvider, objectMapper, mailProperties);

        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"student@example.com\",\"subject\":\"Drive Alert\",\"body\":\"New drive available\"}", Instant.now());
        job.setId(10L);

        emailHandler.handle(job);

        verify(javaMailSender).send(mimeMessage);
    }

    @Test
    @DisplayName("GenericEmailJobHandler should throw IllegalStateException if mail sender 'from' address is unconfigured")
    void genericEmailHandlerShouldFailWhenFromAddressMissing() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(javaMailSender);
        NotificationMailProperties emptyProperties = new NotificationMailProperties("");

        GenericEmailJobHandler emailHandler = new GenericEmailJobHandler(mailSenderProvider, objectMapper, emptyProperties);
        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"student@example.com\",\"subject\":\"Drive Alert\",\"body\":\"New drive available\"}", Instant.now());
        job.setId(11L);

        assertThrows(IllegalStateException.class, () -> emailHandler.handle(job));
        verify(javaMailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("GenericEmailJobHandler should throw IllegalStateException if mailSender is unconfigured")
    void genericEmailHandlerShouldFailWhenSenderMissing() {
        when(mailSenderProvider.getIfAvailable()).thenReturn(null);

        GenericEmailJobHandler emailHandler = new GenericEmailJobHandler(mailSenderProvider, objectMapper, mailProperties);
        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"student@example.com\"}", Instant.now());

        assertThrows(IllegalStateException.class, () -> emailHandler.handle(job));
    }

    @Test
    @DisplayName("ReminderJobHandler should suppress reminder if drive is CANCELLED")
    void reminderHandlerShouldSuppressIfCancelled() throws Exception {
        ReminderJobHandler reminderHandler = new ReminderJobHandler(driveRepository, objectMapper);

        DriveDraft cancelledDrive = new DriveDraft();
        cancelledDrive.setStatus("CANCELLED");
        when(driveRepository.findById(50L)).thenReturn(Optional.of(cancelledDrive));

        JobQueue job = new JobQueue("REMINDER", "{\"driveId\":50}", Instant.now());
        job.setId(20L);

        assertDoesNotThrow(() -> reminderHandler.handle(job));
    }

    @Test
    @DisplayName("ReminderJobHandler should suppress reminder if deadline is in the past")
    void reminderHandlerShouldSuppressIfStaleDeadline() throws Exception {
        ReminderJobHandler reminderHandler = new ReminderJobHandler(driveRepository, objectMapper);

        DriveDraft staleDrive = new DriveDraft();
        staleDrive.setStatus("PUBLISHED");
        staleDrive.setApplicationDeadline(LocalDateTime.now().minusDays(1));
        when(driveRepository.findById(51L)).thenReturn(Optional.of(staleDrive));

        JobQueue job = new JobQueue("REMINDER", "{\"driveId\":51}", Instant.now());
        job.setId(21L);

        assertDoesNotThrow(() -> reminderHandler.handle(job));
    }

    @Test
    @DisplayName("CleanupJobHandler placeholder executes safely without error")
    void cleanupHandlerExecutesSafely() {
        CleanupJobHandler cleanupHandler = new CleanupJobHandler();
        JobQueue job = new JobQueue("CLEANUP", "{}", Instant.now());
        job.setId(30L);

        assertDoesNotThrow(() -> cleanupHandler.handle(job));
    }
}
