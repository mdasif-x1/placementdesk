package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.identity.service.SessionRevocationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Non-transactional CLI orchestration runner for operator-driven TPO password updates.
 * Delegates all transactional database mutations to {@link TpoPasswordUpdateService}
 * before deterministically shutting down the application context.
 */
@Component
@Profile("update-tpo-password")
public class TpoPasswordUpdateRunner implements ApplicationRunner {

    private final TpoPasswordUpdateService tpoPasswordUpdateService;
    private final Environment environment;
    private final ConfigurableApplicationContext applicationContext;

    @Autowired
    public TpoPasswordUpdateRunner(TpoPasswordUpdateService tpoPasswordUpdateService,
                                  Environment environment,
                                  ConfigurableApplicationContext applicationContext) {
        this.tpoPasswordUpdateService = tpoPasswordUpdateService;
        this.environment = environment;
        this.applicationContext = applicationContext;
    }

    public TpoPasswordUpdateRunner(TpoPasswordUpdateService tpoPasswordUpdateService,
                                  Environment environment) {
        this(tpoPasswordUpdateService, environment, null);
    }

    public TpoPasswordUpdateRunner(UserRepository userRepository,
                                  PasswordEncoder passwordEncoder,
                                  Environment environment,
                                  SessionRevocationService sessionRevocationService,
                                  ConfigurableApplicationContext applicationContext) {
        this(new TpoPasswordUpdateService(userRepository, passwordEncoder, sessionRevocationService),
             environment, applicationContext);
    }

    public TpoPasswordUpdateRunner(UserRepository userRepository,
                                  PasswordEncoder passwordEncoder,
                                  Environment environment,
                                  SessionRevocationService sessionRevocationService) {
        this(userRepository, passwordEncoder, environment, sessionRevocationService, null);
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            String rawEmail = getTargetEmail();
            if (rawEmail == null || rawEmail.isBlank()) {
                throw new IllegalStateException("Missing environment variable: PLACEMENTDESK_UPDATE_TPO_EMAIL");
            }

            String email = rawEmail.trim().toLowerCase(Locale.ROOT);
            if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalArgumentException("Invalid TPO email: " + email);
            }

            String rawPassword = getNewPassword();
            if (rawPassword == null || rawPassword.isBlank()) {
                throw new IllegalStateException("Missing environment variable: PLACEMENTDESK_UPDATE_TPO_PASSWORD");
            }

            if (rawPassword.length() < 12) {
                throw new IllegalArgumentException("TPO password must contain at least 12 characters");
            }

            tpoPasswordUpdateService.updatePassword(email, rawPassword);
        } finally {
            if (applicationContext != null && applicationContext.isActive()) {
                applicationContext.close();
            }
        }
    }

    private String getTargetEmail() {
        String email = environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL");
        if (email != null && !email.isBlank()) {
            return email;
        }
        email = environment.getProperty("PLACEMENTDESK_TPO_EMAIL");
        if (email != null && !email.isBlank()) {
            return email;
        }
        return environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL");
    }

    private String getNewPassword() {
        String password = environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD");
        if (password != null && !password.isBlank()) {
            return password;
        }
        return environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD");
    }
}
