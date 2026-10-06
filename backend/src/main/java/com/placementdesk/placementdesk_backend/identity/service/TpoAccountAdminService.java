package com.placementdesk.placementdesk_backend.identity.service;

import com.placementdesk.placementdesk_backend.identity.dto.AccountStateChangeResponse;
import com.placementdesk.placementdesk_backend.identity.dto.StudentAccountSummary;
import com.placementdesk.placementdesk_backend.identity.entity.AccountAuditLog;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.AccountAuditLogRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TpoAccountAdminService {

    private final UserRepository userRepository;
    private final AccountAuditLogRepository auditLogRepository;
    private final SessionRevocationService sessionRevocationService;

    public TpoAccountAdminService(UserRepository userRepository,
                                  AccountAuditLogRepository auditLogRepository,
                                  SessionRevocationService sessionRevocationService) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.sessionRevocationService = sessionRevocationService;
    }

    @Transactional(readOnly = true)
    public Page<StudentAccountSummary> listStudents(String requestedState,
                                                    int page,
                                                    int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Page cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                "Page size must be between 1 and 100"
            );
        }

        String accountState = normalizeStateFilter(requestedState);

        return userRepository.findStudentSummaries(
            RoleName.STUDENT,
            accountState,
            PageRequest.of(page, size)
        );
    }

    @Transactional
    public AccountStateChangeResponse approve(Long studentId,
                                              String actorEmail,
                                              String reason) {
        return changeState(
            studentId,
            actorEmail,
            AccountState.APPROVED,
            "APPROVED",
            reason
        );
    }

    @Transactional
    public AccountStateChangeResponse deactivate(Long studentId,
                                                 String actorEmail,
                                                 String reason) {
        return changeState(
            studentId,
            actorEmail,
            AccountState.DEACTIVATED,
            "DEACTIVATED",
            reason
        );
    }

    @Transactional
    public AccountStateChangeResponse reactivate(Long studentId,
                                                 String actorEmail,
                                                 String reason) {
        return changeState(
            studentId,
            actorEmail,
            AccountState.APPROVED,
            "REACTIVATED",
            reason
        );
    }

    private AccountStateChangeResponse changeState(Long studentId,
                                                   String actorEmail,
                                                   String nextState,
                                                   String eventType,
                                                   String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reason is required");
        }

        User actor = userRepository.findByEmail(actorEmail)
            .orElseThrow(() ->
                new IllegalArgumentException("TPO actor not found"));

        if (!RoleName.TPO.equals(actor.getRole().getName())
            || !AccountState.APPROVED.equals(actor.getAccountState())) {
            throw new IllegalStateException(
                "Only an approved TPO can administer student accounts"
            );
        }

        User student = userRepository.findByIdForUpdate(studentId)
            .orElseThrow(() ->
                new IllegalArgumentException("Student account not found"));

        if (!RoleName.STUDENT.equals(student.getRole().getName())) {
            throw new IllegalArgumentException(
                "Account administration is only allowed for students"
            );
        }

        String currentState = student.getAccountState();

        validateTransition(currentState, nextState);

        student.setAccountState(nextState);
        userRepository.save(student);

        AccountAuditLog auditLog = new AccountAuditLog();
        auditLog.setActor(actor);
        auditLog.setTarget(student);
        auditLog.setEventType(eventType);
        auditLog.setReason(reason.trim());

        auditLogRepository.save(auditLog);

        int revokedSessionCount = 0;

        if (AccountState.DEACTIVATED.equals(nextState)) {
            revokedSessionCount =
                sessionRevocationService.revokeAllFor(student.getEmail());
        }

        return new AccountStateChangeResponse(
            student.getId(),
            student.getEmail(),
            student.getAccountState(),
            eventType,
            reason.trim(),
            revokedSessionCount
        );
    }

    private void validateTransition(String currentState,
                                    String nextState) {
        boolean validTransition =
            AccountState.PENDING_APPROVAL.equals(currentState)
                && AccountState.APPROVED.equals(nextState)
                || AccountState.APPROVED.equals(currentState)
                && AccountState.DEACTIVATED.equals(nextState)
                || AccountState.DEACTIVATED.equals(currentState)
                && AccountState.APPROVED.equals(nextState);

        if (!validTransition) {
            throw new IllegalStateException(
                "Invalid account state transition from "
                    + currentState
                    + " to "
                    + nextState
            );
        }
    }

    private String normalizeStateFilter(String requestedState) {
        if (requestedState == null || requestedState.isBlank()) {
            return null;
        }

        if ("pending".equalsIgnoreCase(requestedState)) {
            return AccountState.PENDING_APPROVAL;
        }

        if ("active".equalsIgnoreCase(requestedState)
            || "approved".equalsIgnoreCase(requestedState)) {
            return AccountState.APPROVED;
        }

        if ("deactivated".equalsIgnoreCase(requestedState)) {
            return AccountState.DEACTIVATED;
        }

        throw new IllegalArgumentException(
            "State must be pending, active or deactivated"
        );
    }
}
