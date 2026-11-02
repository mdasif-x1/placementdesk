package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.notification.config.NotificationMailProperties;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
public class GenericEmailJobHandler implements JobHandler {

    private static final Logger log = LoggerFactory.getLogger(GenericEmailJobHandler.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final ObjectMapper objectMapper;
    private final NotificationMailProperties mailProperties;

    public GenericEmailJobHandler(
        ObjectProvider<JavaMailSender> mailSenderProvider,
        ObjectMapper objectMapper,
        NotificationMailProperties mailProperties
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.objectMapper = objectMapper;
        this.mailProperties = mailProperties;
    }

    @Override
    public String getJobType() {
        return "EMAIL";
    }

    @Override
    public void handle(JobQueue job) throws Exception {
        if (job.getPayload() == null || job.getPayload().isBlank()) {
            throw new IllegalArgumentException("Email job payload cannot be empty");
        }

        JsonNode payload = objectMapper.readTree(job.getPayload());
        String to = payload.path("to").asText();
        String subject = payload.path("subject").asText();
        String body = payload.path("body").asText();

        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("Email recipient 'to' cannot be empty");
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException("JavaMailSender is not configured");
        }

        String fromAddress = mailProperties.requireValidFrom();

        var message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        helper.setFrom(fromAddress);
        helper.setTo(to);
        helper.setSubject(subject != null ? subject : "PlacementDesk Notification");
        helper.setText(body != null ? body : "", false);

        mailSender.send(message);
        log.info("Generic email successfully sent to recipient for job {}", job.getId());
    }
}
