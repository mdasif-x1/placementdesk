package com.placementdesk.placementdesk_backend.identity.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.dto.PasswordResetConfirmRequest;
import com.placementdesk.placementdesk_backend.identity.entity.PasswordResetToken;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.PasswordResetTokenRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.EmailJob;
import com.placementdesk.placementdesk_backend.notification.repository.EmailJobRepository;
import com.placementdesk.placementdesk_backend.notification.service.EmailPayloadEncryptionService;
import com.placementdesk.placementdesk_backend.shared.constant.EmailJobType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

@Service
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;
    private static final long TOKEN_VALIDITY_MINUTES = 30;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailJobRepository emailJobRepository;
    private final EmailPayloadEncryptionService encryptionService;
    private final ObjectMapper objectMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService sessionRevocationService;
    private final SecureRandom secureRandom;

    @Value("${PLACEMENTDESK_FRONTEND_RESET_URL:http://localhost:5173/reset-password}")
    private String resetPageUrl;

    public PasswordResetService(
        UserRepository userRepository,
        PasswordResetTokenRepository tokenRepository,
        EmailJobRepository emailJobRepository,
        EmailPayloadEncryptionService encryptionService,
        ObjectMapper objectMapper,
        PasswordEncoder passwordEncoder,
        SessionRevocationService sessionRevocationService) {

        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.emailJobRepository = emailJobRepository;
        this.encryptionService = encryptionService;
        this.objectMapper = objectMapper;
        this.passwordEncoder = passwordEncoder;
        this.sessionRevocationService = sessionRevocationService;
        this.secureRandom = new SecureRandom();
    }

    @Transactional
    public void requestPasswordReset(String email) {
        userRepository.findByEmail(email)
            .ifPresent(this::createResetJob);
    }

    private void createResetJob(User user) {
        /*
         * Previous unused reset links are invalidated.
         * This ensures that only the newest link remains active.
         */
        tokenRepository.deleteByUserAndUsedAtIsNull(user);

        String rawToken = generateRawToken();
        String tokenHash = sha256(rawToken);

        Instant expiresAt = Instant.now()
            .plus(TOKEN_VALIDITY_MINUTES, ChronoUnit.MINUTES);

        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            tokenHash,
            expiresAt
        );

        /*
         * Only the hash is stored.
         * The raw token is never stored in the database.
         */
        tokenRepository.save(resetToken);

        String resetLink = resetPageUrl
            + "?token="
            + rawToken;

        String emailPayload = createEmailPayload(
            user.getEmail(),
            resetLink
        );

        String encryptedPayload =
            encryptionService.encrypt(emailPayload);

        EmailJob emailJob = new EmailJob(
            EmailJobType.PASSWORD_RESET,
            user.getEmail(),
            encryptedPayload,
            Instant.now()
        );

        /*
         * Email is queued instead of being sent inside
         * the password-reset request.
         */
        emailJobRepository.save(emailJob);
    }

    @Transactional
    public void confirmPasswordReset(
        PasswordResetConfirmRequest request) {

        String tokenHash = sha256(request.token());

        PasswordResetToken resetToken =
            tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() ->
                    new IllegalArgumentException(
                        "Invalid or expired reset token"
                    ));

        if (resetToken.isUsed()) {
            throw new IllegalArgumentException(
                "Reset token has already been used"
            );
        }

        if (resetToken.isExpired()) {
            throw new IllegalArgumentException(
                "Reset token has expired"
            );
        }

        User user = resetToken.getUser();

        String encodedPassword =
            passwordEncoder.encode(request.newPassword());

        user.setPasswordHash(encodedPassword);
        userRepository.save(user);

        /*
         * Mark token as consumed before returning success.
         */
        resetToken.markUsed();
        tokenRepository.save(resetToken);

        /*
         * Password change invalidates all previous sessions.
         */
        sessionRevocationService.revokeAllFor(
            user.getEmail()
        );
    }

    private String generateRawToken() {
        byte[] tokenBytes = new byte[TOKEN_BYTES];

        secureRandom.nextBytes(tokenBytes);

        return Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(tokenBytes);
    }

    private String sha256(String rawToken) {
        try {
            MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                "SHA-256 algorithm is unavailable",
                exception
            );
        }
    }

    private String createEmailPayload(
        String recipient,
        String resetLink) {

        try {
            return objectMapper.writeValueAsString(
                Map.of(
                    "to", recipient,
                    "subject",
                    "Reset your PlacementDesk password",
                    "message",
                    "Use this link to reset your password.",
                    "resetLink", resetLink
                )
            );

        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                "Unable to create reset email payload",
                exception
            );
        }
    }
}
