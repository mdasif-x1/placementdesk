package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.identity.service.SessionRevocationService;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TpoPasswordUpdateRunnerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Environment environment;

    @Mock
    private SessionRevocationService sessionRevocationService;

    @Mock
    private ConfigurableApplicationContext applicationContext;

    private TpoPasswordUpdateRunner runner;

    @BeforeEach
    void setUp() {
        when(applicationContext.isActive()).thenReturn(true);
        runner = new TpoPasswordUpdateRunner(
            userRepository,
            passwordEncoder,
            environment,
            sessionRevocationService,
            applicationContext
        );
    }

    @Test
    @DisplayName("Should successfully update password and revoke sessions for approved TPO")
    void testUpdateSucceedsForApprovedTpo() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("tpo.lead@college.edu");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("BrandNewSecurePassword123!");

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User existingTpo = new User();
        existingTpo.setEmail("tpo.lead@college.edu");
        existingTpo.setRole(tpoRole);
        existingTpo.setAccountState(AccountState.APPROVED);
        existingTpo.setPasswordHash("old_password_hash");

        when(userRepository.findByEmail("tpo.lead@college.edu")).thenReturn(Optional.of(existingTpo));
        when(passwordEncoder.encode("BrandNewSecurePassword123!")).thenReturn("new_bcrypt_hash");

        runner.run(new DefaultApplicationArguments());

        assertEquals("new_bcrypt_hash", existingTpo.getPasswordHash());
        verify(userRepository, times(1)).save(existingTpo);
        verify(sessionRevocationService, times(1)).revokeAllFor("tpo.lead@college.edu");
        verify(applicationContext, times(1)).close();
    }

    @Test
    @DisplayName("Negative: Non-existent email must abort and NEVER create an account")
    void testUpdateThrowsWhenUserDoesNotExist() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("nonexistent.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("BrandNewSecurePassword123!");
        when(userRepository.findByEmail("nonexistent.tpo@college.edu")).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("No account found for email"));
        assertTrue(ex.getMessage().contains("will NOT create a new account"));
        verify(userRepository, never()).save(any());
        verify(sessionRevocationService, never()).revokeAllFor(any());
        verify(applicationContext, times(1)).close();
    }

    @Test
    @DisplayName("Negative: Cannot update Student account via TPO password updater")
    void testUpdateThrowsWhenUserIsStudent() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("student@college.edu");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("BrandNewSecurePassword123!");

        Role studentRole = new Role();
        studentRole.setName(RoleName.STUDENT);

        User student = new User();
        student.setEmail("student@college.edu");
        student.setRole(studentRole);
        student.setAccountState(AccountState.APPROVED);
        student.setPasswordHash("original_student_hash");

        when(userRepository.findByEmail("student@college.edu")).thenReturn(Optional.of(student));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("has role STUDENT, not TPO"));
        assertEquals("original_student_hash", student.getPasswordHash());
        verify(userRepository, never()).save(any());
        verify(sessionRevocationService, never()).revokeAllFor(any());
    }

    @Test
    @DisplayName("Negative: Cannot update DEACTIVATED TPO account")
    void testUpdateThrowsWhenTpoIsDeactivated() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("deactivated.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("BrandNewSecurePassword123!");

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User deactivatedTpo = new User();
        deactivatedTpo.setEmail("deactivated.tpo@college.edu");
        deactivatedTpo.setRole(tpoRole);
        deactivatedTpo.setAccountState(AccountState.DEACTIVATED);
        deactivatedTpo.setPasswordHash("old_hash");

        when(userRepository.findByEmail("deactivated.tpo@college.edu")).thenReturn(Optional.of(deactivatedTpo));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("is in state DEACTIVATED, not APPROVED"));
        assertEquals("old_hash", deactivatedTpo.getPasswordHash());
        verify(userRepository, never()).save(any());
        verify(sessionRevocationService, never()).revokeAllFor(any());
    }

    @Test
    @DisplayName("Negative: Cannot update PENDING_APPROVAL TPO account")
    void testUpdateThrowsWhenTpoIsPendingApproval() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("pending.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("BrandNewSecurePassword123!");

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User pendingTpo = new User();
        pendingTpo.setEmail("pending.tpo@college.edu");
        pendingTpo.setRole(tpoRole);
        pendingTpo.setAccountState(AccountState.PENDING_APPROVAL);

        when(userRepository.findByEmail("pending.tpo@college.edu")).thenReturn(Optional.of(pendingTpo));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("is in state PENDING_APPROVAL, not APPROVED"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Validation: Email format must be valid")
    void testUpdateThrowsWhenEmailInvalid() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("invalid-email-address");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("Invalid TPO email"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Validation: Password must be at least 12 characters")
    void testUpdateThrowsWhenPasswordTooShort() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("Short123!");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("at least 12 characters"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Validation: Throws when email environment variable is missing")
    void testUpdateThrowsWhenEmailMissing() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn(null);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );

        assertTrue(ex.getMessage().contains("Missing environment variable: PLACEMENTDESK_UPDATE_TPO_EMAIL"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Normalization: Normalizes email with whitespace and uppercase")
    void testUpdateNormalizesEmail() {
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_EMAIL")).thenReturn("  TPO.Admin@College.Edu  ");
        when(environment.getProperty("PLACEMENTDESK_UPDATE_TPO_PASSWORD")).thenReturn("BrandNewSecurePassword123!");

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User existingTpo = new User();
        existingTpo.setEmail("tpo.admin@college.edu");
        existingTpo.setRole(tpoRole);
        existingTpo.setAccountState(AccountState.APPROVED);

        when(userRepository.findByEmail("tpo.admin@college.edu")).thenReturn(Optional.of(existingTpo));
        when(passwordEncoder.encode("BrandNewSecurePassword123!")).thenReturn("normalized_hash");

        runner.run(new DefaultApplicationArguments());

        verify(userRepository, times(1)).findByEmail("tpo.admin@college.edu");
        assertEquals("normalized_hash", existingTpo.getPasswordHash());
    }
}
