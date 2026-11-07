package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.shared.config.SecurityConfig;
import com.placementdesk.placementdesk_backend.studentResume.storage.SupabaseStorageClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class BootstrapContextInitializationTest {

    @Nested
    @SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL=admin.tpo@college.edu",
            "PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD=StrongPassword123!"
        }
    )
    @ActiveProfiles({"test", "bootstrap-tpo"})
    class TestProfileBootstrapContextTest {

        @MockitoBean
        private TpoBootstrapRunner tpoBootstrapRunner;

        @MockitoBean
        private SupabaseStorageClient supabaseStorageClient;

        @Autowired
        private SecurityConfig securityConfig;

        @Autowired
        private AuthenticationConfiguration authenticationConfiguration;

        @Autowired
        private AuthenticationManager authenticationManager;

        @Test
        @DisplayName("Test context initializes in non-web mode with bootstrap-tpo and resolves AuthenticationConfiguration")
        void testBootstrapContextLoadsInNonWebMode() {
            assertNotNull(securityConfig, "SecurityConfig bean must be loaded");
            assertNotNull(authenticationConfiguration, "AuthenticationConfiguration bean must be present in non-web mode");
            assertNotNull(authenticationManager, "AuthenticationManager bean must be created successfully");
        }
    }

    @Nested
    @SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:placementdesk_prod_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.flyway.enabled=false",
            "PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL=admin.tpo@college.edu",
            "PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD=StrongPassword123!"
        }
    )
    @ActiveProfiles({"prod", "bootstrap-tpo"})
    class ProdProfileBootstrapContextTest {

        @MockitoBean
        private TpoBootstrapRunner tpoBootstrapRunner;

        @MockitoBean
        private SupabaseStorageClient supabaseStorageClient;

        @Autowired
        private SecurityConfig securityConfig;

        @Autowired
        private AuthenticationConfiguration authenticationConfiguration;

        @Autowired
        private AuthenticationManager authenticationManager;

        @Test
        @DisplayName("Prod profile context initializes in non-web mode with bootstrap-tpo without real credentials")
        void testProdBootstrapContextLoadsInNonWebMode() {
            assertNotNull(securityConfig, "SecurityConfig bean must be loaded in prod profile");
            assertNotNull(authenticationConfiguration, "AuthenticationConfiguration bean must be present in prod profile");
            assertNotNull(authenticationManager, "AuthenticationManager bean must be created in prod profile");
        }
    }
}
