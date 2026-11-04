package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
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
class TpoBootstrapRunnerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Environment environment;

    @Mock
    private SessionRevocationService sessionRevocationService;

    private TpoBootstrapRunner runner;

    @BeforeEach
    void setUp() {
        runner = new TpoBootstrapRunner(
            userRepository,
            roleRepository,
            passwordEncoder,
            environment,
            sessionRevocationService
        );
    }

    @Test
    @DisplayName("Should create new approved TPO user when user does not exist")
    void testBootstrapCreatesNewUser() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("admin.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("StrongSecurePassword123!");
        when(userRepository.findByEmail("admin.tpo@college.edu")).thenReturn(Optional.empty());

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);
        when(roleRepository.findByName(RoleName.TPO)).thenReturn(Optional.of(tpoRole));
        when(passwordEncoder.encode("StrongSecurePassword123!")).thenReturn("encoded_hash");

        runner.run(new DefaultApplicationArguments());

        verify(userRepository, times(1)).save(argThat(user ->
            "admin.tpo@college.edu".equals(user.getEmail()) &&
            "encoded_hash".equals(user.getPasswordHash()) &&
            AccountState.APPROVED.equals(user.getAccountState()) &&
            RoleName.TPO.equals(user.getRole().getName())
        ));
        verify(sessionRevocationService, never()).revokeAllFor(any());
    }

    @Test
    @DisplayName("Should update password hash and revoke active sessions when approved TPO user already exists")
    void testBootstrapUpdatesExistingApprovedTpoPassword() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("admin.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("NewSecurePassword123!");

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User existingTpo = new User();
        existingTpo.setEmail("admin.tpo@college.edu");
        existingTpo.setRole(tpoRole);
        existingTpo.setAccountState(AccountState.APPROVED);
        existingTpo.setPasswordHash("old_hash");

        when(userRepository.findByEmail("admin.tpo@college.edu")).thenReturn(Optional.of(existingTpo));
        when(passwordEncoder.encode("NewSecurePassword123!")).thenReturn("new_hash");

        runner.run(new DefaultApplicationArguments());

        assertEquals("new_hash", existingTpo.getPasswordHash());
        verify(userRepository, times(1)).save(existingTpo);
        verify(sessionRevocationService, times(1)).revokeAllFor("admin.tpo@college.edu");
    }

    @Test
    @DisplayName("Should throw IllegalStateException when email environment variable is missing")
    void testBootstrapThrowsWhenEmailMissing() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn(null);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );
        assertTrue(ex.getMessage().contains("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw IllegalStateException when password environment variable is missing")
    void testBootstrapThrowsWhenPasswordMissing() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("admin.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("   ");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );
        assertTrue(ex.getMessage().contains("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when password is less than 12 characters")
    void testBootstrapThrowsWhenPasswordTooShort() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("admin.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("Short123!");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );
        assertTrue(ex.getMessage().contains("at least 12 characters"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when email format is invalid")
    void testBootstrapThrowsWhenEmailInvalid() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("not-an-email");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("StrongSecurePassword123!");

        assertThrows(IllegalArgumentException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw IllegalStateException and never modify account if email belongs to non-TPO user")
    void testBootstrapRefusesToModifyStudentAccount() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("student@college.edu");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("StrongSecurePassword123!");

        Role studentRole = new Role();
        studentRole.setName(RoleName.STUDENT);

        User studentUser = new User();
        studentUser.setEmail("student@college.edu");
        studentUser.setRole(studentRole);
        studentUser.setAccountState(AccountState.APPROVED);
        studentUser.setPasswordHash("student_secure_hash");

        when(userRepository.findByEmail("student@college.edu")).thenReturn(Optional.of(studentUser));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            runner.run(new DefaultApplicationArguments())
        );
        assertTrue(ex.getMessage().contains("Email belongs to another account"));
        assertEquals("student_secure_hash", studentUser.getPasswordHash());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should normalize email with whitespace and uppercase correctly")
    void testBootstrapNormalizesEmail() {
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("  Admin.Tpo@College.Edu  ");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("StrongSecurePassword123!");
        when(userRepository.findByEmail("admin.tpo@college.edu")).thenReturn(Optional.empty());

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);
        when(roleRepository.findByName(RoleName.TPO)).thenReturn(Optional.of(tpoRole));
        when(passwordEncoder.encode("StrongSecurePassword123!")).thenReturn("encoded_hash");

        runner.run(new DefaultApplicationArguments());

        verify(userRepository, times(1)).findByEmail("admin.tpo@college.edu");
        verify(userRepository, times(1)).save(argThat(user ->
            "admin.tpo@college.edu".equals(user.getEmail())
        ));
    }

    @Test
    @DisplayName("Should close application context upon completion when context is provided")
    void testBootstrapClosesApplicationContext() {
        ConfigurableApplicationContext mockContext = mock(ConfigurableApplicationContext.class);
        when(mockContext.isActive()).thenReturn(true);

        TpoBootstrapRunner runnerWithContext = new TpoBootstrapRunner(
            userRepository,
            roleRepository,
            passwordEncoder,
            environment,
            sessionRevocationService,
            mockContext
        );

        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL")).thenReturn("admin.tpo@college.edu");
        when(environment.getProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD")).thenReturn("StrongSecurePassword123!");
        when(userRepository.findByEmail("admin.tpo@college.edu")).thenReturn(Optional.empty());

        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);
        when(roleRepository.findByName(RoleName.TPO)).thenReturn(Optional.of(tpoRole));
        when(passwordEncoder.encode("StrongSecurePassword123!")).thenReturn("encoded_hash");

        runnerWithContext.run(new DefaultApplicationArguments());

        verify(mockContext, times(1)).close();
    }
}
