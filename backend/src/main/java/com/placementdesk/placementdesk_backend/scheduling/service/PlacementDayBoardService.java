package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.InterviewSessionResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.LiveScheduleEvent;
import com.placementdesk.placementdesk_backend.scheduling.dto.PlacementBoardResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service orchestrating Placement-Day operations board and attendance tracking (T42, T43).
 * Strictly decoupled from academic round results (DriveRoundResult).
 */
@Service
@Slf4j
public class PlacementDayBoardService {

    private final InterviewSessionRepository sessionRepository;
    private final InterviewAllocationRepository allocationRepository;
    private final DriveRoundRepository driveRoundRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Autowired
    public PlacementDayBoardService(
        InterviewSessionRepository sessionRepository,
        InterviewAllocationRepository allocationRepository,
        DriveRoundRepository driveRoundRepository,
        StudentProfileRepository studentProfileRepository,
        ApplicationEventPublisher eventPublisher
    ) {
        this.sessionRepository = sessionRepository;
        this.allocationRepository = allocationRepository;
        this.driveRoundRepository = driveRoundRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.eventPublisher = eventPublisher;
    }

    public PlacementDayBoardService(
        InterviewSessionRepository sessionRepository,
        InterviewAllocationRepository allocationRepository,
        DriveRoundRepository driveRoundRepository,
        StudentProfileRepository studentProfileRepository
    ) {
        this(sessionRepository, allocationRepository, driveRoundRepository, studentProfileRepository, null);
    }

    /**
     * Lazily synchronizes published round allocations into session records and delivers board state.
     */
    @Transactional
    public PlacementBoardResponse getBoard(Long roundId, Long panelId, Long roomId) {
        DriveRound round = driveRoundRepository.findById(roundId)
            .orElseThrow(() -> new IllegalArgumentException("Drive round not found: " + roundId));

        // 1. Sync published allocations into sessions if missing
        syncPublishedAllocationsToSessions(roundId);

        // 2. Fetch filtered sessions
        List<InterviewSession> sessions = sessionRepository.findBoardSessionsWithFilters(roundId, panelId, roomId);

        // 3. Bulk fetch student profiles for rollNumber & branch
        Set<Long> studentIds = sessions.stream()
            .map(s -> s.getStudent().getId())
            .collect(Collectors.toSet());

        Map<Long, StudentProfile> profileMap = studentIds.isEmpty()
            ? Collections.emptyMap()
            : studentProfileRepository.findByUser_IdIn(studentIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity(), (a, b) -> a));

        List<InterviewSessionResponse> responses = sessions.stream()
            .map(s -> mapToResponse(s, profileMap.get(s.getStudent().getId())))
            .toList();

        // 4. Compute statistics
        long totalCount = responses.size();
        long scheduledCount = responses.stream().filter(s -> InterviewSession.STATE_SCHEDULED.equals(s.state())).count();
        long checkedInCount = responses.stream().filter(s -> InterviewSession.STATE_CHECKED_IN.equals(s.state())).count();
        long waitingCount = responses.stream().filter(s -> InterviewSession.STATE_WAITING.equals(s.state())).count();
        long inProgressCount = responses.stream().filter(s -> InterviewSession.STATE_IN_PROGRESS.equals(s.state())).count();
        long completedCount = responses.stream().filter(s -> InterviewSession.STATE_COMPLETED.equals(s.state())).count();
        long absentCount = responses.stream().filter(s -> InterviewSession.STATE_ABSENT.equals(s.state())).count();

        return new PlacementBoardResponse(
            roundId,
            totalCount,
            scheduledCount,
            checkedInCount,
            waitingCount,
            inProgressCount,
            completedCount,
            absentCount,
            responses
        );
    }

    /**
     * Ensures all active, published allocations for the round have a corresponding InterviewSession.
     */
    @Transactional
    public void syncPublishedAllocationsToSessions(Long roundId) {
        List<InterviewAllocation> allocations = allocationRepository.findScheduledByRoundIdWithDetails(roundId);

        for (InterviewAllocation alloc : allocations) {
            if (alloc.isPublished() && !sessionRepository.existsByAllocation_Id(alloc.getId())) {
                InterviewSession session = new InterviewSession(
                    alloc,
                    alloc.getDrive(),
                    alloc.getRound(),
                    alloc.getStudent(),
                    alloc.getPanel(),
                    alloc.getPanelMember(),
                    alloc.getRoom()
                );
                session.setState(InterviewSession.STATE_SCHEDULED);
                sessionRepository.save(session);
            }
        }
    }

    /**
     * Validates and transitions an interview session state with pessimistic locking.
     */
    @Transactional
    public InterviewSessionResponse transitionSession(Long sessionId, String action, String notes, String tpoEmail) {
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("Action must be provided for session transition");
        }

        InterviewSession session = sessionRepository.findByIdForUpdate(sessionId)
            .orElseThrow(() -> new IllegalArgumentException("Interview session not found: " + sessionId));

        String currentState = session.getState();
        String normalizedAction = action.trim().toUpperCase();
        LocalDateTime now = LocalDateTime.now();

        switch (normalizedAction) {
            case "CHECK_IN" -> {
                if (!InterviewSession.STATE_SCHEDULED.equals(currentState)) {
                    throw new IllegalArgumentException("Cannot check in: Session is currently in state '" + currentState + "' (expected SCHEDULED)");
                }
                session.setState(InterviewSession.STATE_CHECKED_IN);
                session.setCheckedInAt(now);
            }
            case "WAIT", "CALL_CANDIDATE" -> {
                if (!InterviewSession.STATE_CHECKED_IN.equals(currentState)) {
                    throw new IllegalArgumentException("Cannot move to waiting: Session is currently in state '" + currentState + "' (expected CHECKED_IN)");
                }
                session.setState(InterviewSession.STATE_WAITING);
                session.setWaitingAt(now);
            }
            case "START", "START_INTERVIEW" -> {
                if (!InterviewSession.STATE_WAITING.equals(currentState) && !InterviewSession.STATE_CHECKED_IN.equals(currentState)) {
                    throw new IllegalArgumentException("Cannot start interview: Session is currently in state '" + currentState + "' (expected CHECKED_IN or WAITING)");
                }
                session.setState(InterviewSession.STATE_IN_PROGRESS);
                session.setStartedAt(now);
            }
            case "COMPLETE", "COMPLETE_INTERVIEW" -> {
                if (!InterviewSession.STATE_IN_PROGRESS.equals(currentState)) {
                    throw new IllegalArgumentException("Cannot complete interview: Session is currently in state '" + currentState + "' (expected IN_PROGRESS)");
                }
                session.setState(InterviewSession.STATE_COMPLETED);
                session.setCompletedAt(now);
            }
            case "MARK_ABSENT" -> {
                if (InterviewSession.STATE_COMPLETED.equals(currentState)) {
                    throw new IllegalArgumentException("Cannot mark completed interview as absent");
                }
                if (InterviewSession.STATE_ABSENT.equals(currentState)) {
                    throw new IllegalArgumentException("Candidate is already marked absent");
                }
                session.setState(InterviewSession.STATE_ABSENT);
                session.setAbsentAt(now);
            }
            case "RE_CHECK_IN" -> {
                if (!InterviewSession.STATE_ABSENT.equals(currentState)) {
                    throw new IllegalArgumentException("Cannot re-check in: Session is currently in state '" + currentState + "' (expected ABSENT)");
                }
                session.setState(InterviewSession.STATE_CHECKED_IN);
                session.setCheckedInAt(now);
                session.setAbsentAt(null);
            }
            default -> throw new IllegalArgumentException("Unknown or unsupported placement-day board action: " + action);
        }

        if (notes != null && !notes.isBlank()) {
            String notePrefix = "[" + normalizedAction + " by " + (tpoEmail != null ? tpoEmail : "TPO") + " at " + now + "]: ";
            String existingNotes = session.getNotes() != null ? session.getNotes() + "\n" : "";
            session.setNotes(existingNotes + notePrefix + notes.trim());
        }

        InterviewSession saved = sessionRepository.save(session);
        log.info("Transitioned session id={} from '{}' to '{}' via action '{}' by {}",
            saved.getId(), currentState, saved.getState(), normalizedAction, tpoEmail);

        // Broadcast live update event for board & student subscribers (T43)
        if (eventPublisher != null) {
            eventPublisher.publishEvent(LiveScheduleEvent.forSession(
                "SESSION_UPDATED",
                saved.getRound().getId(),
                saved.getId(),
                saved.getAllocation().getId(),
                saved.getStudent().getId()
            ));
        }

        StudentProfile profile = studentProfileRepository.findByUser_Id(saved.getStudent().getId()).orElse(null);
        return mapToResponse(saved, profile);
    }

    /**
     * Retrieves session details by ID.
     */
    @Transactional(readOnly = true)
    public InterviewSessionResponse getSessionDetails(Long sessionId) {
        InterviewSession session = sessionRepository.findByIdWithDetails(sessionId)
            .orElseThrow(() -> new IllegalArgumentException("Interview session not found: " + sessionId));

        StudentProfile profile = studentProfileRepository.findByUser_Id(session.getStudent().getId()).orElse(null);
        return mapToResponse(session, profile);
    }

    private InterviewSessionResponse mapToResponse(InterviewSession s, StudentProfile profile) {
        InterviewAllocation a = s.getAllocation();
        String studentName = profile != null && profile.getFullName() != null && !profile.getFullName().isBlank()
            ? profile.getFullName()
            : s.getStudent().getEmail();

        String rollNumber = profile != null ? profile.getRollNumber() : null;
        String branch = profile != null ? profile.getBranch() : null;

        return new InterviewSessionResponse(
            s.getId(),
            a != null ? a.getId() : null,
            s.getDrive().getId(),
            s.getDrive().getTitle(),
            s.getRound().getId(),
            s.getRound().getRoundSequence(),
            s.getRound().getName(),
            s.getStudent().getId(),
            studentName,
            s.getStudent().getEmail(),
            rollNumber,
            branch,
            s.getPanel() != null ? s.getPanel().getId() : null,
            s.getPanel() != null ? s.getPanel().getName() : null,
            s.getPanelMember() != null ? s.getPanelMember().getId() : null,
            s.getPanelMember() != null ? s.getPanelMember().getName() : null,
            s.getRoom() != null ? s.getRoom().getId() : null,
            s.getRoom() != null ? s.getRoom().getName() : null,
            s.getRoom() != null ? s.getRoom().getBuilding() : null,
            a != null ? a.getStartTime() : null,
            a != null ? a.getEndTime() : null,
            s.getState(),
            s.getCheckedInAt(),
            s.getWaitingAt(),
            s.getStartedAt(),
            s.getCompletedAt(),
            s.getAbsentAt(),
            s.getNotes(),
            s.getCreatedAt(),
            s.getUpdatedAt()
        );
    }
}
