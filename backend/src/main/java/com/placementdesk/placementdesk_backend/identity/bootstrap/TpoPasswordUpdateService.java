package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.entity.User;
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
 * Dedicated transactional service for operator-driven TPO password update operations.
 * Isolates database mutation boundaries from CLI application context shutdown orchestration.
 */
@Service
public class TpoPasswordUpdateService {

    private static final Logger log =
        LoggerFactory.getLogger(TpoPasswordUpdateService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService sessionRevocationService;

    @Autowired
    public TpoPasswordUpdateService(UserRepository userRepository,
                                   PasswordEncoder passwordEncoder,
                                   SessionRevocationService sessionRevocationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionRevocationService = sessionRevocationService;
    }

    public TpoPasswordUpdateService(UserRepository userRepository,
                                   PasswordEncoder passwordEncoder) {
        this(userRepository, passwordEncoder, null);
    }

    /**
     * Atomically updates the password hash and revokes all active sessions
     * for an existing approved TPO user.
     *
     * @param email       normalized, validated target TPO email
     * @param rawPassword validated password meeting complexity requirements
     */
    @Transactional
    public void updatePassword(String email, String rawPassword) {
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
    }
}

