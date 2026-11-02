package com.placementdesk.placementdesk_backend.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for outgoing notification emails.
 */
@Component
@ConfigurationProperties(prefix = "placementdesk.mail")
public class NotificationMailProperties {

    /**
     * Configured sender address for outgoing system emails.
     * Mapped to SPRING_MAIL_FROM or PLACEMENTDESK_MAIL_FROM in production.
     */
    private String from;

    public NotificationMailProperties() {
    }

    public NotificationMailProperties(String from) {
        this.from = from;
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public boolean hasValidFrom() {
        return from != null && !from.trim().isBlank() && from.contains("@");
    }

    public String requireValidFrom() {
        if (!hasValidFrom()) {
            throw new IllegalStateException(
                "Configured mail sender 'from' address is missing or invalid. " +
                "Configure SPRING_MAIL_FROM or PLACEMENTDESK_MAIL_FROM in production."
            );
        }
        return from.trim();
    }
}

