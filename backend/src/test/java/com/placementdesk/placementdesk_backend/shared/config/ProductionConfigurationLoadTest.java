package com.placementdesk.placementdesk_backend.shared.config;

import com.placementdesk.placementdesk_backend.notification.config.NotificationMailProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("prod")
@TestPropertySource(properties = {
    "SPRING_DATASOURCE_URL=jdbc:h2:mem:prod_cfg_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
    "SPRING_DATASOURCE_USERNAME=sa",
    "SPRING_DATASOURCE_PASSWORD=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "PLACEMENTDESK_STORAGE_SUPABASE_URL=https://dummy.supabase.co",
    "PLACEMENTDESK_STORAGE_SUPABASE_SERVICE_ROLE_KEY=dummy-service-role-key",
    "PLACEMENTDESK_STORAGE_SUPABASE_BUCKET=student-resumes",
    "SPRING_MAIL_FROM=no-reply@placementdesk.domain.org"
})
class ProductionConfigurationLoadTest {

    @Autowired
    private Environment environment;

    @Autowired
    private NotificationMailProperties mailProperties;

    @Test
    @DisplayName("Production profile binds SPRING_MAIL_FROM correctly to NotificationMailProperties")
    void prodProfileBindsMailFromCorrectly() {
        assertNotNull(mailProperties, "NotificationMailProperties bean should be loaded");
        assertEquals("no-reply@placementdesk.domain.org", mailProperties.getFrom());
        assertTrue(mailProperties.hasValidFrom());
        assertEquals("no-reply@placementdesk.domain.org", mailProperties.requireValidFrom());
    }

    @Test
    @DisplayName("Production profile loads management.health.mail.enabled as false")
    void prodProfileDisablesMailHealthContributor() {
        assertEquals("false", environment.getProperty("management.health.mail.enabled"),
            "management.health.mail.enabled should be explicitly false in production profile");
    }
}
