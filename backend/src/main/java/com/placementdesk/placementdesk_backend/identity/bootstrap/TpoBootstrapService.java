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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dedicated transactional service for TPO bootstrap persistence operations.
 * Isolates database mutation boundaries from CLI application context shutdown orchestration.
 */
@Service
public class TpoBootstrapService {

    private static final Logger log =
        LoggerFactory.getLogger(TpoBootstrapService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService sessionRevocationService;

    @Autowired
    public TpoBootstrapService(UserRepository userRepository,
                               RoleRepository roleRepository,
                               PasswordEncoder passwordEncoder,
                               SessionRevocationService sessionRevocationService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionRevocationService = sessionRevocationService;
    }

    public TpoBootstrapService(UserRepository userRepository,
                               RoleRepository roleRepository,
                               PasswordEncoder passwordEncoder) {
        this(userRepository, roleRepository, passwordEncoder, null);
    }

    /**
     * Atomically creates a new approved TPO user or updates the password hash
     * and revokes active sessions for an existing approved TPO user.
     *
     * @param email       normalized, validated target TPO email
     * @param rawPassword validated password meeting complexity requirements
     */
    @Transactional
    public void bootstrapTpo(String email, String rawPassword) {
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
    }
}

