package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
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

@Component
@Profile("bootstrap-tpo")
public class TpoBootstrapRunner implements ApplicationRunner {

    private static final Logger log =
        LoggerFactory.getLogger(TpoBootstrapRunner.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;
    private final SessionRevocationService sessionRevocationService;
    private final ConfigurableApplicationContext applicationContext;

    @Autowired
    public TpoBootstrapRunner(UserRepository userRepository,
                              RoleRepository roleRepository,
                              PasswordEncoder passwordEncoder,
                              Environment environment,
                              SessionRevocationService sessionRevocationService,
                              ConfigurableApplicationContext applicationContext) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
        this.sessionRevocationService = sessionRevocationService;
        this.applicationContext = applicationContext;
    }

    public TpoBootstrapRunner(UserRepository userRepository,
                              RoleRepository roleRepository,
                              PasswordEncoder passwordEncoder,
                              Environment environment,
                              SessionRevocationService sessionRevocationService) {
        this(userRepository, roleRepository, passwordEncoder, environment, sessionRevocationService, null);
    }

    public TpoBootstrapRunner(UserRepository userRepository,
                              RoleRepository roleRepository,
                              PasswordEncoder passwordEncoder,
                              Environment environment) {
        this(userRepository, roleRepository, passwordEncoder, environment, null, null);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            String email = required("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")
                .trim()
                .toLowerCase(Locale.ROOT);

            String rawPassword = required("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD");

            if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalArgumentException("Invalid TPO email");
            }

            if (rawPassword.length() < 12) {
                throw new IllegalArgumentException(
                    "TPO password must contain at least 12 characters"
                );
            }

            User existingUser = userRepository.findByEmail(email).orElse(null);

            if (existingUser != null) {
                if (RoleName.TPO.equals(existingUser.getRole().getName())
                    && AccountState.APPROVED.equals(existingUser.getAccountState())) {
                    existingUser.setPasswordHash(passwordEncoder.encode(rawPassword));
                    userRepository.save(existingUser);
                    if (sessionRevocationService != null) {
                        sessionRevocationService.revokeAllFor(existingUser.getEmail());
                    }
                    log.info("Approved TPO already exists. Password hash updated and existing sessions revoked successfully.");
                    return;
                }

                throw new IllegalStateException(
                    "Email belongs to another account. Bootstrap will not modify it."
                );
            }

            Role tpoRole = roleRepository.findByName(RoleName.TPO)
                .orElseThrow(() ->
                    new IllegalStateException("TPO role not found"));

            User tpo = new User();
            tpo.setEmail(email);
            tpo.setPasswordHash(passwordEncoder.encode(rawPassword));
            tpo.setRole(tpoRole);
            tpo.setAccountState(AccountState.APPROVED);

            userRepository.save(tpo);

            log.info("TPO bootstrap completed. Remove bootstrap credentials now.");
        } finally {
            if (applicationContext != null && applicationContext.isActive()) {
                applicationContext.close();
            }
        }
    }

    private String required(String environmentVariable) {
        String value = environment.getProperty(environmentVariable);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                "Missing environment variable: " + environmentVariable
            );
        }

        return value;
    }
}
