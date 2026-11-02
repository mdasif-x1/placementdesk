package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.identity.service.SessionRevocationService;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Dedicated CLI runner for operator-driven TPO password updates.
 * Activated strictly under the 'update-tpo-password' profile.
 *
 * Guarantees:
 * 1. Only updates an existing, APPROVED user with role TPO.
 * 2. Never creates a new user (aborts if email does not exist).
 * 3. Never promotes or modifies Student or non-APPROVED accounts.
 * 4. Uses the application's configured PasswordEncoder.
 * 5. Immediately revokes all active sessions for the targeted TPO.
 * 6. Shuts down the application context cleanly upon completion so CLI scripts do not hang.
 */
@Component
@Profile("update-tpo-password")
public class TpoPasswordUpdateRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TpoPasswordUpdateRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final SessionRevocationService sessionRevocationService;
    private final ConfigurableApplicationContext applicationContext;

    @Autowired
    public TpoPasswordUpdateRunner(UserRepository userRepository,
                                  PasswordEncoder passwordEncoder,
                                  Environment environment,
                                  SessionRevocationService sessionRevocationService,
                                  ConfigurableApplicationContext applicationContext) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.sessionRevocationService = sessionRevocationService;
        this.applicationContext = applicationContext;
    }

    public TpoPasswordUpdateRunner(UserRepository userRepository,
                                  PasswordEncoder passwordEncoder,
                                  Environment environment,
                                  SessionRevocationService sessionRevocationService) {
        this(userRepository, passwordEncoder, environment, sessionRevocationService, null);
    }

    @Override
    @Transactional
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

            User existingUser = userRepository.findByEmail(email).orElse(null);

            if (existingUser == null) {
                throw new IllegalArgumentException(
                    "Cannot update password: No account found for email: " + email +
                    ". The password-update operation will NOT create a new account."
                );
            }

            if (existingUser.getRole() == null || !RoleName.TPO.equals(existingUser.getRole().getName())) {
                String roleName = existingUser.getRole() != null ? existingUser.getRole().getName() : "null";
                throw new IllegalStateException(
                    "Cannot update password: User " + email + " has role " + roleName +
                    ", not TPO. Password update rejected."
                );
            }

            if (!AccountState.APPROVED.equals(existingUser.getAccountState())) {
                throw new IllegalStateException(
                    "Cannot update password: TPO account " + email + " is in state " +
                    existingUser.getAccountState() + ", not APPROVED. Password update rejected."
                );
            }

            existingUser.setPasswordHash(passwordEncoder.encode(rawPassword));
            userRepository.save(existingUser);

            if (sessionRevocationService != null) {
                sessionRevocationService.revokeAllFor(existingUser.getEmail());
            }

            log.info("TPO password updated successfully and active sessions revoked for: {}", email);
        } finally {
            // Close the application context so the JVM process terminates cleanly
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
        password = environment.getProperty("PLACEMENTDESK_TPO_PASSWORD");
        if (password != null && !password.isBlank()) {
            return password;
        }
        return environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD");
    }
}
