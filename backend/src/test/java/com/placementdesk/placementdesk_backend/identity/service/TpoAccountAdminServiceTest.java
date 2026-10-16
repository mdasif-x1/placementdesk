package com.placementdesk.placementdesk_backend.identity.service;

import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.identity.dto.AccountStateChangeResponse;
import com.placementdesk.placementdesk_backend.identity.entity.AccountAuditLog;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.AccountAuditLogRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TpoAccountAdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AccountAuditLogRepository auditLogRepository;

    @Mock
    private SessionRevocationService sessionRevocationService;

    @Mock
    private AcademicRecordRepository academicRecordRepository;

    @Mock
    private StudentProfileService studentProfileService;

    @Mock
    private StudentResumeService studentResumeService;

    private TpoAccountAdminService adminService;

    private User tpoActor;
    private Role tpoRole;
    private Role studentRole;

    @BeforeEach
    void setUp() {
        adminService = new TpoAccountAdminService(
            userRepository,
            auditLogRepository,
            sessionRevocationService,
            academicRecordRepository,
            studentProfileService,
            studentResumeService
        );

        tpoRole = new Role();
        tpoRole.setId(1L);
        tpoRole.setName(RoleName.TPO);

        studentRole = new Role();
        studentRole.setId(2L);
        studentRole.setName(RoleName.STUDENT);

        tpoActor = new User();
        tpoActor.setId(99L);
        tpoActor.setEmail("tpo@example.com");
        tpoActor.setRole(tpoRole);
        tpoActor.setAccountState(AccountState.APPROVED);
    }

    @Test
    void approveShouldTransitionPendingToApprovedAndLogAudit() {
        User student = createStudent(101L, "student@example.com", AccountState.PENDING_APPROVAL);

        when(userRepository.findByEmail("tpo@example.com")).thenReturn(Optional.of(tpoActor));
        when(userRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(student));

        AccountStateChangeResponse response = adminService.approve(
            101L,
            "tpo@example.com",
            "Verified physical college identity card"
        );

        assertEquals(AccountState.APPROVED, student.getAccountState());
        assertEquals("APPROVED", response.eventType());
        assertEquals(0, response.revokedSessionCount());

        verify(userRepository).save(student);

        ArgumentCaptor<AccountAuditLog> auditCaptor = ArgumentCaptor.forClass(AccountAuditLog.class);
        verify(auditLogRepository).save(auditCaptor.capture());
        AccountAuditLog log = auditCaptor.getValue();
        assertEquals(tpoActor, log.getActor());
        assertEquals(student, log.getTarget());
        assertEquals("APPROVED", log.getEventType());
        assertEquals("Verified physical college identity card", log.getReason());

        verify(sessionRevocationService, never()).revokeAllFor(any());
    }

    @Test
    void deactivateShouldTransitionToDeactivatedRevokeSessionsAndLogAudit() {
        User student = createStudent(101L, "student@example.com", AccountState.APPROVED);

        when(userRepository.findByEmail("tpo@example.com")).thenReturn(Optional.of(tpoActor));
        when(userRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(student));
        when(sessionRevocationService.revokeAllFor("student@example.com")).thenReturn(2);

        AccountStateChangeResponse response = adminService.deactivate(
            101L,
            "tpo@example.com",
            "Disciplinary suspension"
        );

        assertEquals(AccountState.DEACTIVATED, student.getAccountState());
        assertEquals("DEACTIVATED", response.eventType());
        assertEquals(2, response.revokedSessionCount());

        verify(userRepository).save(student);
        verify(sessionRevocationService).revokeAllFor("student@example.com");

        ArgumentCaptor<AccountAuditLog> auditCaptor = ArgumentCaptor.forClass(AccountAuditLog.class);
        verify(auditLogRepository).save(auditCaptor.capture());
        assertEquals("DEACTIVATED", auditCaptor.getValue().getEventType());
        assertEquals("Disciplinary suspension", auditCaptor.getValue().getReason());
    }

    @Test
    void reactivateShouldTransitionFromDeactivatedToApproved() {
        User student = createStudent(101L, "student@example.com", AccountState.DEACTIVATED);

        when(userRepository.findByEmail("tpo@example.com")).thenReturn(Optional.of(tpoActor));
        when(userRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(student));

        AccountStateChangeResponse response = adminService.reactivate(
            101L,
            "tpo@example.com",
            "Suspension revoked after clearance"
        );

        assertEquals(AccountState.APPROVED, student.getAccountState());
        assertEquals("REACTIVATED", response.eventType());
        verify(userRepository).save(student);
    }

    @Test
    void adminActionShouldRejectNonTpoActor() {
        User nonTpo = new User();
        nonTpo.setEmail("student1@example.com");
        nonTpo.setRole(studentRole);
        nonTpo.setAccountState(AccountState.APPROVED);

        when(userRepository.findByEmail("student1@example.com")).thenReturn(Optional.of(nonTpo));

        assertThrows(
            IllegalStateException.class,
            () -> adminService.approve(101L, "student1@example.com", "Valid reason")
        );

        verify(userRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void adminActionShouldRejectInvalidStateTransition() {
        // Pending student cannot be directly deactivated without approval first
        User student = createStudent(101L, "student@example.com", AccountState.PENDING_APPROVAL);

        when(userRepository.findByEmail("tpo@example.com")).thenReturn(Optional.of(tpoActor));
        when(userRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(student));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> adminService.deactivate(101L, "tpo@example.com", "Reason")
        );

        assertEquals("Invalid account state transition from PENDING_APPROVAL to DEACTIVATED", ex.getMessage());
        verify(sessionRevocationService, never()).revokeAllFor(any());
    }

    @Test
    void adminActionShouldRequireReason() {
        assertThrows(
            IllegalArgumentException.class,
            () -> adminService.approve(101L, "tpo@example.com", "   ")
        );
    }

    private User createStudent(Long id, String email, String state) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setRole(studentRole);
        user.setAccountState(state);
        return user;
    }
}
