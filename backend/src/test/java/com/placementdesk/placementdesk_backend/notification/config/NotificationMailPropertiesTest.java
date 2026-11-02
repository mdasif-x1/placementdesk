package com.placementdesk.placementdesk_backend.notification.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotificationMailPropertiesTest {

    @Test
    @DisplayName("Valid email address is recognized and required")
    void validEmailPassesValidation() {
        NotificationMailProperties properties = new NotificationMailProperties("alerts@example.com");
        assertTrue(properties.hasValidFrom());
        assertEquals("alerts@example.com", properties.requireValidFrom());
    }

    @Test
    @DisplayName("Email with leading/trailing whitespace is trimmed")
    void whitespaceEmailIsTrimmed() {
        NotificationMailProperties properties = new NotificationMailProperties("  notifications@domain.org  ");
        assertTrue(properties.hasValidFrom());
        assertEquals("notifications@domain.org", properties.requireValidFrom());
    }

    @Test
    @DisplayName("Null, blank, or invalid email throws IllegalStateException with actionable message")
    void invalidEmailThrowsIllegalStateException() {
        NotificationMailProperties nullProp = new NotificationMailProperties(null);
        assertFalse(nullProp.hasValidFrom());
        IllegalStateException exNull = assertThrows(IllegalStateException.class, nullProp::requireValidFrom);
        assertTrue(exNull.getMessage().contains("SPRING_MAIL_FROM"));

        NotificationMailProperties emptyProp = new NotificationMailProperties("");
        assertFalse(emptyProp.hasValidFrom());
        assertThrows(IllegalStateException.class, emptyProp::requireValidFrom);

        NotificationMailProperties whitespaceProp = new NotificationMailProperties("   ");
        assertFalse(whitespaceProp.hasValidFrom());
        assertThrows(IllegalStateException.class, whitespaceProp::requireValidFrom);

        NotificationMailProperties noAtProp = new NotificationMailProperties("invalid-address");
        assertFalse(noAtProp.hasValidFrom());
        assertThrows(IllegalStateException.class, noAtProp::requireValidFrom);
    }
}

