package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.scheduling.dto.LiveScheduleEvent;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationIssueResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationSummaryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ResolveIssueRequest;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.entity.SchedulingReconciliationIssue;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.SchedulingReconciliationIssueRepository;
import com.placementdesk.placementdesk_backend.shared.config.CorrelationIdFilter;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service that scans for scheduling and live placement-day operational inconsistencies (T44).
 * Supports safe, audited repairs for TPO officers while strictly preserving the academic result invariant.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SchedulingReconciliationService {

    private final SchedulingReconciliationIssueRepository issueRepository;
    private final InterviewSessionRepository sessionRepository;
    private final InterviewAllocationRepository allocationRepository;
    private final DriveRoundRepository roundRepository;
    private final DriveRoundResultRepository roundResultRepository;
    private final SchedulingAllocationService allocationService;
    private final ApplicationEventPublisher eventPublisher;

    public static final int DEFAULT_STALE_THRESHOLD_MINUTES = 90;

    /**
     * Scheduled background reconciliation running every 15 minutes.
     */
    @Transactional
    @Scheduled(cron = "0 */15 * * * *")
    public void runScheduledReconciliation() {
        String correlationId = CorrelationIdFilter.getCurrentCorrelationId();
        log.info("[{}] Triggering scheduled placement-day reconciliation job", correlationId);
        runReconciliation(DEFAULT_STALE_THRESHOLD_MINUTES);
    }

    /**
     * Executes reconciliation scanning across interview sessions and published allocations.
     * Idempotent: repeated runs do not generate duplicate open issues.
     */
    @Transactional
    public ReconciliationSummaryResponse runReconciliation(int staleThresholdMinutes) {
        String correlationId = CorrelationIdFilter.getCurrentCorrelationId();
        LocalDateTime now = LocalDateTime.now();
        log.info("[{}] Commencing scheduling reconciliation scan (stale threshold: {} mins)", correlationId, staleThresholdMinutes);

        int newlyDetected = 0;

        // 1. SCAN FOR STALE IN-PROGRESS SESSIONS
        List<InterviewSession> inProgressSessions = sessionRepository.findAll().stream()
            .filter(s -> InterviewSession.STATE_IN_PROGRESS.equals(s.getState()))
            .toList();

        for (InterviewSession session : inProgressSessions) {
            LocalDateTime startedAt = session.getStartedAt();
            if (startedAt != null) {
                long durationMinutes = Duration.between(startedAt, now).toMinutes();
                if (durationMinutes >= staleThresholdMinutes) {
                    boolean alreadyReported = issueRepository.existsByIssueTypeAndSessionIdAndStatus(
                        SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS,
                        session.getId(),
                        SchedulingReconciliationIssue.STATUS_OPEN
                    );

                    if (!alreadyReported) {
                        SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
                        issue.setIssueType(SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS);
                        issue.setDriveId(session.getDrive().getId());
                        issue.setRoundId(session.getRound().getId());
                        issue.setSessionId(session.getId());
                        issue.setAllocationId(session.getAllocation().getId());
                        issue.setStudentId(session.getStudent().getId());
                        issue.setSeverity(SchedulingReconciliationIssue.SEVERITY_CRITICAL);
                        issue.setStatus(SchedulingReconciliationIssue.STATUS_OPEN);
                        issue.setDetails("Interview session #" + session.getId() + " has been IN_PROGRESS for " +
                            durationMinutes + " minutes (started at " + startedAt + ") without completion.");
                        issue.setCorrelationId(correlationId);
                        issue.setDetectedAt(now);
                        issueRepository.save(issue);
                        newlyDetected++;
                        log.warn("[{}] Detected STALE_IN_PROGRESS_SESSION: session ID {}", correlationId, session.getId());
                    }
                }
            }
        }

        // 2. SCAN FOR ORPHAN SESSIONS (linked allocation cancelled but session remains active)
        List<InterviewSession> activeSessions = sessionRepository.findAll().stream()
            .filter(s -> !InterviewSession.STATE_COMPLETED.equals(s.getState()) && !InterviewSession.STATE_ABSENT.equals(s.getState()))
            .toList();

        for (InterviewSession session : activeSessions) {
            InterviewAllocation alloc = session.getAllocation();
            if (alloc == null || "CANCELLED".equalsIgnoreCase(alloc.getStatus())) {
                boolean alreadyReported = issueRepository.existsByIssueTypeAndSessionIdAndStatus(
                    SchedulingReconciliationIssue.TYPE_ORPHAN_SESSION,
                    session.getId(),
                    SchedulingReconciliationIssue.STATUS_OPEN
                );

                if (!alreadyReported) {
                    SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
                    issue.setIssueType(SchedulingReconciliationIssue.TYPE_ORPHAN_SESSION);
                    issue.setDriveId(session.getDrive().getId());
                    issue.setRoundId(session.getRound().getId());
                    issue.setSessionId(session.getId());
                    issue.setAllocationId(alloc != null ? alloc.getId() : null);
                    issue.setStudentId(session.getStudent().getId());
                    issue.setSeverity(SchedulingReconciliationIssue.SEVERITY_WARNING);
                    issue.setStatus(SchedulingReconciliationIssue.STATUS_OPEN);
                    issue.setDetails("Session #" + session.getId() + " is active (" + session.getState() +
                        ") but linked allocation #" + (alloc != null ? alloc.getId() : "null") + " is CANCELLED.");
                    issue.setCorrelationId(correlationId);
                    issue.setDetectedAt(now);
                    issueRepository.save(issue);
                    newlyDetected++;
                    log.warn("[{}] Detected ORPHAN_SESSION: session ID {}", correlationId, session.getId());
                }
            }
        }

        // 3. SCAN FOR INVALID PARTICIPANT SCHEDULES (active allocation for deactivated or disqualified student)
        List<InterviewAllocation> scheduledAllocations = allocationRepository.findAll().stream()
            .filter(a -> "SCHEDULED".equals(a.getStatus()))
            .toList();

        for (InterviewAllocation alloc : scheduledAllocations) {
            User student = alloc.getStudent();
            boolean invalid = false;
            String reason = null;

            if (!"APPROVED".equalsIgnoreCase(student.getAccountState())) {
                invalid = true;
                reason = "Student account state is " + student.getAccountState() + " (not APPROVED)";
            } else if (alloc.getRound().getRoundSequence() > 1) {
                DriveRound previousRound = roundRepository.findByDrive_IdAndRoundSequence(
                    alloc.getDrive().getId(),
                    alloc.getRound().getRoundSequence() - 1
                ).orElse(null);

                if (previousRound != null) {
                    DriveRoundResult prevResult = roundResultRepository.findByRound_IdAndStudent_Id(
                        previousRound.getId(),
                        student.getId()
                    ).orElse(null);

                    if (prevResult == null || !"QUALIFIED".equalsIgnoreCase(prevResult.getStatus())) {
                        invalid = true;
                        reason = "Prerequisite failed: missing or unqualified result in previous Round " + previousRound.getRoundSequence();
                    }
                }
            }

            if (invalid) {
                boolean alreadyReported = issueRepository.existsByIssueTypeAndAllocationIdAndStatus(
                    SchedulingReconciliationIssue.TYPE_INVALID_PARTICIPANT,
                    alloc.getId(),
                    SchedulingReconciliationIssue.STATUS_OPEN
                );

                if (!alreadyReported) {
                    SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
                    issue.setIssueType(SchedulingReconciliationIssue.TYPE_INVALID_PARTICIPANT);
                    issue.setDriveId(alloc.getDrive().getId());
                    issue.setRoundId(alloc.getRound().getId());
                    issue.setAllocationId(alloc.getId());
                    issue.setStudentId(student.getId());
                    issue.setSeverity(SchedulingReconciliationIssue.SEVERITY_WARNING);
                    issue.setStatus(SchedulingReconciliationIssue.STATUS_OPEN);
                    issue.setDetails("Scheduled allocation #" + alloc.getId() + " violates eligibility: " + reason);
                    issue.setCorrelationId(correlationId);
                    issue.setDetectedAt(now);
                    issueRepository.save(issue);
                    newlyDetected++;
                    log.warn("[{}] Detected INVALID_PARTICIPANT_SCHEDULE: allocation ID {}", correlationId, alloc.getId());
                }
            }
        }

        long openCount = issueRepository.countByStatus(SchedulingReconciliationIssue.STATUS_OPEN);
        long resolvedCount = issueRepository.countByStatus(SchedulingReconciliationIssue.STATUS_RESOLVED);

        log.info("[{}] Reconciliation scan completed: newlyDetected={}, openCount={}, resolvedCount={}",
            correlationId, newlyDetected, openCount, resolvedCount);

        return new ReconciliationSummaryResponse(openCount, resolvedCount, newlyDetected, now);
    }

    /**
     * Resolves a reconciliation issue with audited TPO actor and action.
     * Concurrency safe via pessimistic lock on issue and targeted entities.
     */
    @Transactional
    public ReconciliationIssueResponse resolveIssue(Long issueId, ResolveIssueRequest request, String tpoEmail) {
        String correlationId = CorrelationIdFilter.getCurrentCorrelationId();
        log.info("[{}] TPO {} executing repair action '{}' on reconciliation issue {}",
            correlationId, tpoEmail, request.action(), issueId);

        SchedulingReconciliationIssue issue = issueRepository.findByIdForUpdate(issueId)
            .orElseThrow(() -> new IllegalArgumentException("Reconciliation issue not found: " + issueId));

        if (!SchedulingReconciliationIssue.STATUS_OPEN.equals(issue.getStatus())) {
            throw new IllegalStateException("Issue #" + issueId + " is already " + issue.getStatus() + " and cannot be repaired again");
        }

        String action = request.action().trim().toUpperCase();
        String notes = request.notes().trim();

        // Perform specific repair action
        switch (action) {
            case "FORCE_COMPLETE_SESSION": {
                if (issue.getSessionId() == null) {
                    throw new IllegalArgumentException("Cannot FORCE_COMPLETE_SESSION: missing session ID on issue");
                }
                InterviewSession session = sessionRepository.findByIdForUpdate(issue.getSessionId())
                    .orElseThrow(() -> new IllegalArgumentException("Session not found: " + issue.getSessionId()));
                session.setState(InterviewSession.STATE_COMPLETED);
                session.setCompletedAt(LocalDateTime.now());
                session.setNotes((session.getNotes() != null ? session.getNotes() + "\n" : "") +
                    "[REPAIRED by " + tpoEmail + "] " + notes);
                sessionRepository.save(session);

                // Publish live event for board update
                eventPublisher.publishEvent(LiveScheduleEvent.forSession(
                    "SESSION_UPDATED",
                    session.getRound().getId(),
                    session.getId(),
                    session.getAllocation().getId(),
                    session.getStudent().getId()
                ));
                break;
            }
            case "MARK_SESSION_ABSENT": {
                if (issue.getSessionId() == null) {
                    throw new IllegalArgumentException("Cannot MARK_SESSION_ABSENT: missing session ID on issue");
                }
                InterviewSession session = sessionRepository.findByIdForUpdate(issue.getSessionId())
                    .orElseThrow(() -> new IllegalArgumentException("Session not found: " + issue.getSessionId()));
                session.setState(InterviewSession.STATE_ABSENT);
                session.setAbsentAt(LocalDateTime.now());
                session.setNotes((session.getNotes() != null ? session.getNotes() + "\n" : "") +
                    "[REPAIRED by " + tpoEmail + "] " + notes);
                sessionRepository.save(session);

                eventPublisher.publishEvent(LiveScheduleEvent.forSession(
                    "SESSION_UPDATED",
                    session.getRound().getId(),
                    session.getId(),
                    session.getAllocation().getId(),
                    session.getStudent().getId()
                ));
                break;
            }
            case "RESET_SESSION_TO_SCHEDULED": {
                if (issue.getSessionId() == null) {
                    throw new IllegalArgumentException("Cannot RESET_SESSION_TO_SCHEDULED: missing session ID on issue");
                }
                InterviewSession session = sessionRepository.findByIdForUpdate(issue.getSessionId())
                    .orElseThrow(() -> new IllegalArgumentException("Session not found: " + issue.getSessionId()));
                session.setState(InterviewSession.STATE_SCHEDULED);
                session.setStartedAt(null);
                session.setNotes((session.getNotes() != null ? session.getNotes() + "\n" : "") +
                    "[RESET by " + tpoEmail + "] " + notes);
                sessionRepository.save(session);

                eventPublisher.publishEvent(LiveScheduleEvent.forSession(
                    "SESSION_UPDATED",
                    session.getRound().getId(),
                    session.getId(),
                    session.getAllocation().getId(),
                    session.getStudent().getId()
                ));
                break;
            }
            case "CANCEL_ALLOCATION": {
                if (issue.getAllocationId() == null) {
                    throw new IllegalArgumentException("Cannot CANCEL_ALLOCATION: missing allocation ID on issue");
                }
                allocationService.cancelAllocation(issue.getAllocationId(), "Reconciliation Repair: " + notes, tpoEmail);
                break;
            }
            case "DISMISS": {
                issue.setStatus(SchedulingReconciliationIssue.STATUS_DISMISSED);
                issue.setResolutionAction("DISMISSED");
                issue.setResolutionNotes(notes);
                issue.setResolvedBy(tpoEmail);
                issue.setResolvedAt(LocalDateTime.now());
                issue.setCorrelationId(correlationId);
                return ReconciliationIssueResponse.fromEntity(issueRepository.save(issue));
            }
            default:
                throw new IllegalArgumentException("Unsupported repair action: " + action +
                    ". Allowed actions: FORCE_COMPLETE_SESSION, MARK_SESSION_ABSENT, RESET_SESSION_TO_SCHEDULED, CANCEL_ALLOCATION, DISMISS");
        }

        issue.setStatus(SchedulingReconciliationIssue.STATUS_RESOLVED);
        issue.setResolutionAction(action);
        issue.setResolutionNotes(notes);
        issue.setResolvedBy(tpoEmail);
        issue.setResolvedAt(LocalDateTime.now());
        issue.setCorrelationId(correlationId);

        log.info("[{}] Successfully resolved issue #{} with action {}", correlationId, issueId, action);
        return ReconciliationIssueResponse.fromEntity(issueRepository.save(issue));
    }

    /**
     * Lists reconciliation issues with optional status filter and pagination.
     */
    @Transactional(readOnly = true)
    public Page<ReconciliationIssueResponse> getIssues(String status, Pageable pageable) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            return issueRepository.findByStatusOrderByDetectedAtDesc(status.toUpperCase(), pageable)
                .map(ReconciliationIssueResponse::fromEntity);
        }
        return issueRepository.findAllByOrderByDetectedAtDesc(pageable)
            .map(ReconciliationIssueResponse::fromEntity);
    }
}
