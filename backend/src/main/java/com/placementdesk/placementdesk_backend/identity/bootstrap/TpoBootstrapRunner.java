package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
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
 * Non-transactional CLI orchestration runner for TPO bootstrap.
 * Delegates all transactional database mutations to {@link TpoBootstrapService}
 * before deterministically shutting down the application context.
 */
@Component
@Profile("bootstrap-tpo")
public class TpoBootstrapRunner implements ApplicationRunner {

    private final TpoBootstrapService tpoBootstrapService;
    private final Environment environment;
    private final ConfigurableApplicationContext applicationContext;

    @Autowired
    public TpoBootstrapRunner(TpoBootstrapService tpoBootstrapService,
                              Environment environment,
                              ConfigurableApplicationContext applicationContext) {
        this.tpoBootstrapService = tpoBootstrapService;
        this.environment = environment;
        this.applicationContext = applicationContext;
    }

    public TpoBootstrapRunner(TpoBootstrapService tpoBootstrapService,
                              Environment environment) {
        this(tpoBootstrapService, environment, null);
    }

    public TpoBootstrapRunner(UserRepository userRepository,
                              RoleRepository roleRepository,
                              PasswordEncoder passwordEncoder,
                              Environment environment,
                              SessionRevocationService sessionRevocationService,
                              ConfigurableApplicationContext applicationContext) {
        this(new TpoBootstrapService(userRepository, roleRepository, passwordEncoder, sessionRevocationService),
             environment, applicationContext);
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

            tpoBootstrapService.bootstrapTpo(email, rawPassword);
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
