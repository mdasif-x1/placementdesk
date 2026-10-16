package com.placementdesk.placementdesk_backend.identity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.dto.PasswordResetConfirmRequest;
import com.placementdesk.placementdesk_backend.identity.entity.PasswordResetToken;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.PasswordResetTokenRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.EmailJob;
import com.placementdesk.placementdesk_backend.notification.repository.EmailJobRepository;
import com.placementdesk.placementdesk_backend.notification.service.EmailPayloadEncryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private EmailJobRepository emailJobRepository;

    @Mock
    private EmailPayloadEncryptionService encryptionService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SessionRevocationService sessionRevocationService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private PasswordResetService passwordResetService;

    @BeforeEach
    void setUp() {
        passwordResetService = new PasswordResetService(
            userRepository,
            tokenRepository,
            emailJobRepository,
            encryptionService,
            objectMapper,
            passwordEncoder,
            sessionRevocationService
        );
    }

    @Test
    void requestPasswordResetShouldIgnoreUnknownEmailSilently() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        passwordResetService.requestPasswordReset("unknown@example.com");

        verify(tokenRepository, never()).save(any());
        verify(emailJobRepository, never()).save(any());
    }

    @Test
    void requestPasswordResetShouldInvalidateOldTokensAndCreateHashedTokenAndEmailJob() {
        User user = new User();
        user.setId(10L);
        user.setEmail("student@example.com");

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(encryptionService.encrypt(anyString())).thenReturn("enc:payload");

        passwordResetService.requestPasswordReset("student@example.com");

        verify(tokenRepository).deleteByUserAndUsedAtIsNull(user);

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());

        PasswordResetToken savedToken = tokenCaptor.getValue();
        assertEquals(user, savedToken.getUser());
        assertNotNull(savedToken.getTokenHash());
        assertEquals(64, savedToken.getTokenHash().length());
        assertTrue(savedToken.getExpiresAt().isAfter(Instant.now().plus(28, ChronoUnit.MINUTES)));

        ArgumentCaptor<EmailJob> jobCaptor = ArgumentCaptor.forClass(EmailJob.class);
        verify(emailJobRepository).save(jobCaptor.capture());
        assertEquals("student@example.com", jobCaptor.getValue().getRecipient());
        assertEquals("enc:payload", jobCaptor.getValue().getEncryptedPayload());
    }

    @Test
    void confirmPasswordResetShouldUpdatePasswordMarkUsedAndRevokeSessions() {
        String rawToken = "my-secure-random-token-12345678901234";
        String tokenHash = sha256(rawToken);

        User user = new User();
        user.setId(10L);
        user.setEmail("student@example.com");
        user.setPasswordHash("oldHash");

        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            tokenHash,
            Instant.now().plus(20, ChronoUnit.MINUTES)
        );

        when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(resetToken));
        when(passwordEncoder.encode("newPassword123!")).thenReturn("newEncodedHash");

        PasswordResetConfirmRequest request = new PasswordResetConfirmRequest(rawToken, "newPassword123!");
        passwordResetService.confirmPasswordReset(request);

        assertEquals("newEncodedHash", user.getPasswordHash());
        verify(userRepository).save(user);
        assertTrue(resetToken.isUsed());
        verify(tokenRepository).save(resetToken);
        verify(sessionRevocationService).revokeAllFor("student@example.com");
    }

    @Test
    void confirmPasswordResetShouldRejectInvalidToken() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        PasswordResetConfirmRequest request = new PasswordResetConfirmRequest("nonExistentToken", "newPassword123!");

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> passwordResetService.confirmPasswordReset(request)
        );

        assertEquals("Invalid or expired reset token", ex.getMessage());
        verify(sessionRevocationService, never()).revokeAllFor(anyString());
    }

    @Test
    void confirmPasswordResetShouldRejectAlreadyUsedToken() {
        String rawToken = "used-token";
        String tokenHash = sha256(rawToken);

        User user = new User();
        user.setEmail("student@example.com");

        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            tokenHash,
            Instant.now().plus(20, ChronoUnit.MINUTES)
        );
        resetToken.markUsed();

        when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(resetToken));

        PasswordResetConfirmRequest request = new PasswordResetConfirmRequest(rawToken, "newPassword123!");

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> passwordResetService.confirmPasswordReset(request)
        );

        assertEquals("Reset token has already been used", ex.getMessage());
        verify(sessionRevocationService, never()).revokeAllFor(anyString());
    }

    @Test
    void confirmPasswordResetShouldRejectExpiredToken() {
        String rawToken = "expired-token";
        String tokenHash = sha256(rawToken);

        User user = new User();
        user.setEmail("student@example.com");

        PasswordResetToken resetToken = new PasswordResetToken(
            user,
            tokenHash,
            Instant.now().minus(5, ChronoUnit.MINUTES)
        );

        when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(resetToken));

        PasswordResetConfirmRequest request = new PasswordResetConfirmRequest(rawToken, "newPassword123!");

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> passwordResetService.confirmPasswordReset(request)
        );

        assertEquals("Reset token has expired", ex.getMessage());
        verify(sessionRevocationService, never()).revokeAllFor(anyString());
    }

    private String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
