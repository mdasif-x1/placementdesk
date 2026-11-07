package com.placementdesk.placementdesk_backend.identity.bootstrap;

import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.identity.service.SessionRevocationService;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import com.placementdesk.placementdesk_backend.studentResume.storage.SupabaseStorageClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Transactional integration test verifying:
 * 1. Transactional boundary commits cleanly to JDBC/Hibernate before context shutdown.
 * 2. Transaction rollback safely restores previous state on downstream failure.
 * 3. Existing approved TPO accounts update only password hash and revoke sessions.
 * 4. Ineligible accounts (e.g. Student accounts) remain untouched.
 * 5. Runner orchestrates service call and synchronous context shutdown without sleeps or races.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
class TpoBootstrapRunnerTransactionalIntegrationTest {

    @MockitoBean
    private SupabaseStorageClient supabaseStorageClient;

    @MockitoBean
    private SessionRevocationService sessionRevocationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TpoBootstrapService tpoBootstrapService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Role tpoRole;
    private Role studentRole;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        tpoRole = roleRepository.findByName(RoleName.TPO).orElseGet(() -> {
            Role role = new Role();
            role.setName(RoleName.TPO);
            return roleRepository.save(role);
        });
        studentRole = roleRepository.findByName(RoleName.STUDENT).orElseGet(() -> {
            Role role = new Role();
            role.setName(RoleName.STUDENT);
            return roleRepository.save(role);
        });
    }

    @Test
    @DisplayName("Existing approved TPO updates only password hash and commits before context shutdown")
    void testExistingTpoPasswordUpdateCommitsSuccessfully() {
        String email = "241513@kit.ac.in";
        String initialPassword = "OldInitialPassword123!";
        String newPassword = "NewBootstrapPassword123!";

        User existingTpo = new User();
        existingTpo.setEmail(email);
        existingTpo.setPasswordHash(passwordEncoder.encode(initialPassword));
        existingTpo.setRole(tpoRole);
        existingTpo.setAccountState(AccountState.APPROVED);
        userRepository.save(existingTpo);

        ConfigurableApplicationContext mockContext = mock(ConfigurableApplicationContext.class);
        when(mockContext.isActive()).thenReturn(true);

        MockEnvironment mockEnv = new MockEnvironment();
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL", email);
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD", newPassword);

        TpoBootstrapRunner runner = new TpoBootstrapRunner(
            tpoBootstrapService,
            mockEnv,
            mockContext
        );

        // Run orchestration
        runner.run(new DefaultApplicationArguments());

        // Context must be closed after execution
        verify(mockContext, times(1)).close();
        verify(sessionRevocationService, times(1)).revokeAllFor(email);

        // Database must reflect committed transaction
        User updatedTpo = userRepository.findByEmail(email).orElseThrow();
        assertTrue(
            passwordEncoder.matches(newPassword, updatedTpo.getPasswordHash()),
            "Password hash in database must match the newly updated bootstrap password"
        );
        assertFalse(
            passwordEncoder.matches(initialPassword, updatedTpo.getPasswordHash()),
            "Old password hash must no longer match"
        );
        assertEquals(RoleName.TPO, updatedTpo.getRole().getName(), "Role must remain TPO");
        assertEquals(AccountState.APPROVED, updatedTpo.getAccountState(), "Account state must remain APPROVED");
    }

    @Test
    @DisplayName("New TPO creation commits cleanly with APPROVED state and TPO role")
    void testNewTpoCreationCommitsSuccessfully() {
        String email = "new.tpo.bootstrap@kit.ac.in";
        String rawPassword = "BrandNewPassword123!";

        ConfigurableApplicationContext mockContext = mock(ConfigurableApplicationContext.class);
        when(mockContext.isActive()).thenReturn(true);

        MockEnvironment mockEnv = new MockEnvironment();
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL", email);
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD", rawPassword);

        TpoBootstrapRunner runner = new TpoBootstrapRunner(
            tpoBootstrapService,
            mockEnv,
            mockContext
        );

        runner.run(new DefaultApplicationArguments());

        verify(mockContext, times(1)).close();

        User createdTpo = userRepository.findByEmail(email).orElseThrow();
        assertEquals(AccountState.APPROVED, createdTpo.getAccountState());
        assertEquals(RoleName.TPO, createdTpo.getRole().getName());
        assertTrue(
            passwordEncoder.matches(rawPassword, createdTpo.getPasswordHash()),
            "Password hash in database must match the bootstrap password"
        );
    }

    @Test
    @DisplayName("Ineligible existing account (e.g. Student) is rejected and remains completely untouched")
    void testIneligibleAccountRemainsUntouched() {
        String email = "student.registered@kit.ac.in";
        String initialPassword = "StudentPassword123!";
        String attemptedPassword = "AttemptedTpoPassword123!";

        User student = new User();
        student.setEmail(email);
        student.setPasswordHash(passwordEncoder.encode(initialPassword));
        student.setRole(studentRole);
        student.setAccountState(AccountState.APPROVED);
        userRepository.save(student);

        ConfigurableApplicationContext mockContext = mock(ConfigurableApplicationContext.class);
        when(mockContext.isActive()).thenReturn(true);

        MockEnvironment mockEnv = new MockEnvironment();
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL", email);
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD", attemptedPassword);

        TpoBootstrapRunner runner = new TpoBootstrapRunner(
            tpoBootstrapService,
            mockEnv,
            mockContext
        );

        assertThrows(IllegalStateException.class, () -> {
            runner.run(new DefaultApplicationArguments());
        });

        // Context must still be cleanly closed via finally block
        verify(mockContext, times(1)).close();

        // Student account must be completely untouched
        User unchangedStudent = userRepository.findByEmail(email).orElseThrow();
        assertEquals(RoleName.STUDENT, unchangedStudent.getRole().getName());
        assertEquals(AccountState.APPROVED, unchangedStudent.getAccountState());
        assertTrue(
            passwordEncoder.matches(initialPassword, unchangedStudent.getPasswordHash()),
            "Password hash must remain student's initial password"
        );
    }

    @Test
    @DisplayName("Transactional rollback occurs if session revocation fails downstream")
    void testTransactionalRollbackOnSessionRevocationFailure() {
        String email = "241513@kit.ac.in";
        String initialPassword = "OldInitialPassword123!";
        String newPassword = "NewBootstrapPassword123!";

        User existingTpo = new User();
        existingTpo.setEmail(email);
        existingTpo.setPasswordHash(passwordEncoder.encode(initialPassword));
        existingTpo.setRole(tpoRole);
        existingTpo.setAccountState(AccountState.APPROVED);
        userRepository.save(existingTpo);

        doThrow(new RuntimeException("Simulated session revocation failure"))
            .when(sessionRevocationService).revokeAllFor(email);

        assertThrows(RuntimeException.class, () -> {
            tpoBootstrapService.bootstrapTpo(email, newPassword);
        });

        User unchangedTpo = userRepository.findByEmail(email).orElseThrow();
        assertTrue(
            passwordEncoder.matches(initialPassword, unchangedTpo.getPasswordHash()),
            "Password hash must roll back to initial password when session revocation fails"
        );
    }

    @Test
    @DisplayName("Deterministic execution: service completes transaction before runner shuts down context")
    void testContextShutdownOccursAfterTransactionalServiceReturns() {
        TpoBootstrapService mockService = mock(TpoBootstrapService.class);
        ConfigurableApplicationContext mockContext = mock(ConfigurableApplicationContext.class);
        when(mockContext.isActive()).thenReturn(true);

        MockEnvironment mockEnv = new MockEnvironment();
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL", "admin@college.edu");
        mockEnv.setProperty("PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD", "StrongPassword123!");

        TpoBootstrapRunner runner = new TpoBootstrapRunner(
            mockService,
            mockEnv,
            mockContext
        );

        runner.run(new DefaultApplicationArguments());

        InOrder inOrder = inOrder(mockService, mockContext);
        inOrder.verify(mockService).bootstrapTpo("admin@college.edu", "StrongPassword123!");
        inOrder.verify(mockContext).close();
    }
}
