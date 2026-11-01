package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAvailabilitySlotRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelMemberRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewRoomRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.LiveScheduleEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.notification.service.JobQueueService;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationHistoryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CancelAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.GenerateProposalRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishedScheduleVersionResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.RescheduleAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleAcknowledgementResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleProposalResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleQueueParticipantResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.StudentScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocationHistory;
import com.placementdesk.placementdesk_backend.scheduling.entity.PublishedScheduleVersion;
import com.placementdesk.placementdesk_backend.scheduling.entity.ScheduleAcknowledgement;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationHistoryRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.PublishedScheduleVersionRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.ScheduleAcknowledgementRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
@Slf4j
public class SchedulingAllocationService {

    private final InterviewAllocationRepository allocationRepository;
    private final InterviewRoomRepository roomRepository;
    private final InterviewPanelRepository panelRepository;
    private final InterviewPanelMemberRepository panelMemberRepository;
    private final InterviewAvailabilitySlotRepository availabilitySlotRepository;
    private final DriveDraftRepository driveDraftRepository;
    private final DriveRoundRepository driveRoundRepository;
    private final DriveApplicationRepository applicationRepository;
    private final DriveRoundResultRepository roundResultRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final AcademicRecordRepository academicRecordRepository;
    private final DeterministicScheduleProposalService proposalService;
    private final PublishedScheduleVersionRepository publishedVersionRepository;
    private final ScheduleAcknowledgementRepository acknowledgementRepository;
    private final InterviewAllocationHistoryRepository historyRepository;
    private final InAppNotificationRepository notificationRepository;
    private final JobQueueService jobQueueService;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager transactionManager;
    private final ApplicationEventPublisher eventPublisher;

    private static final int DEFAULT_MAX_RETRIES = 3;

    /**
     * Entry point with bounded retry for transient pessimistic lock contention / deadlocks.
     * Each attempt executes in its own isolated transaction.
     */
    public AllocationResponse allocateInterviewWithRetry(CreateAllocationRequest request, String tpoEmail) {
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);

        int attempts = 0;
        while (true) {
            attempts++;
            try {
                return txTemplate.execute(status -> executeAllocateInterview(request, tpoEmail));
            } catch (PessimisticLockingFailureException ex) {
                log.warn("Pessimistic lock contention on attempt {} of {}: {}", attempts, DEFAULT_MAX_RETRIES, ex.getMessage());
                if (attempts >= DEFAULT_MAX_RETRIES) {
                    throw ex;
                }
                try {
                    // Exponential backoff with random jitter to prevent convoying
                    int jitter = ThreadLocalRandom.current().nextInt(25, 75);
                    Thread.sleep((attempts * 50L) + jitter);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Allocation interrupted during lock backoff", ie);
                }
            }
        }
    }

    /**
     * Executes manual allocation inside a strict transaction with canonical lock ordering.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AllocationResponse executeAllocateInterview(CreateAllocationRequest request, String tpoEmail) {
        validateTimeOrder(request.startTime(), request.endTime());

        // 1. CANONICAL LOCK ORDERING to prevent circular wait deadlocks:
        //    Order: Room (by ID) -> Panel (by ID) -> PanelMember (by ID) -> Student (by ID)
        InterviewRoom room = roomRepository.findByIdForUpdate(request.roomId())
            .orElseThrow(() -> new IllegalArgumentException("Interview room not found: " + request.roomId()));

        InterviewPanel panel = panelRepository.findByIdForUpdate(request.panelId())
            .orElseThrow(() -> new IllegalArgumentException("Interview panel not found: " + request.panelId()));

        InterviewPanelMember member = null;
        if (request.panelMemberId() != null) {
            member = panelMemberRepository.findByIdForUpdate(request.panelMemberId())
                .orElseThrow(() -> new IllegalArgumentException("Panel member not found: " + request.panelMemberId()));
        }

        User student = userRepository.findByIdForUpdate(request.studentId())
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + request.studentId()));

        User tpo = tpoEmail != null ? userRepository.findByEmail(tpoEmail).orElse(null) : null;

        // 2. RESOURCE ACTIVE STATUS VALIDATION
        if (!room.isActive()) {
            throw new SchedulingConflictException("RESOURCE_INACTIVE", "Room '" + room.getName() + "' is deactivated and cannot receive new allocations");
        }
        if (!panel.isActive()) {
            throw new SchedulingConflictException("RESOURCE_INACTIVE", "Panel '" + panel.getName() + "' is deactivated and cannot receive new allocations");
        }
        if (member != null && !member.isActive()) {
            throw new SchedulingConflictException("RESOURCE_INACTIVE", "Interviewer '" + member.getName() + "' is deactivated and cannot receive new allocations");
        }
        if (member != null && !member.getPanel().getId().equals(panel.getId())) {
            throw new IllegalArgumentException("Interviewer '" + member.getName() + "' does not belong to panel '" + panel.getName() + "'");
        }

        // 3. DRIVE & ROUND STATUS VALIDATION
        DriveDraft drive = driveDraftRepository.findById(request.driveId())
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + request.driveId()));
        if ("CANCELLED".equals(drive.getStatus()) || "COMPLETED".equals(drive.getStatus())) {
            throw new IllegalStateException("Cannot schedule interviews for a " + drive.getStatus() + " drive");
        }

        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(request.roundId(), request.driveId())
            .orElseThrow(() -> new IllegalArgumentException("Round " + request.roundId() + " not found for drive " + request.driveId()));
        if (round.isResultsPublished()) {
            throw new IllegalStateException("Round " + round.getRoundSequence() + " results are already published and locked");
        }

        // 4. STUDENT PARTICIPATION & PREREQUISITE ELIGIBILITY
        DriveApplication application = applicationRepository.findByDrive_IdAndStudent_Id(request.driveId(), request.studentId())
            .orElseThrow(() -> new SchedulingConflictException("STUDENT_NOT_APPLIED", "Student " + student.getEmail() + " has not applied to drive '" + drive.getTitle() + "'"));

        if ("WITHDRAWN".equals(application.getStatus())) {
            throw new SchedulingConflictException("APPLICATION_WITHDRAWN", "Student " + student.getEmail() + " has withdrawn their application");
        }

        if (round.getRoundSequence() > 1) {
            DriveRound previousRound = driveRoundRepository.findByDrive_IdAndRoundSequence(request.driveId(), round.getRoundSequence() - 1)
                .orElseThrow(() -> new IllegalStateException("Previous round not found for prerequisite verification"));

            DriveRoundResult prevResult = roundResultRepository.findByRound_IdAndStudent_Id(previousRound.getId(), request.studentId())
                .orElse(null);

            if (prevResult == null || !"QUALIFIED".equalsIgnoreCase(prevResult.getStatus())) {
                throw new SchedulingConflictException(
                    "PREREQUISITE_FAILED",
                    "Student " + student.getEmail() + " did not qualify Round " + previousRound.getRoundSequence() + " (status: " + (prevResult != null ? prevResult.getStatus() : "NO_RECORD") + ")"
                );
            }
        }

        // 5. DUPLICATE ACTIVE ALLOCATION CHECK FOR SAME ROUND
        if (allocationRepository.existsByRound_IdAndStudent_IdAndStatus(request.roundId(), request.studentId(), "SCHEDULED")) {
            throw new SchedulingConflictException(
                "DUPLICATE_STUDENT_ROUND_ALLOCATION",
                "Student " + student.getEmail() + " already has an active interview allocation for Round " + round.getRoundSequence()
            );
        }

        // 6. INTERVIEWER AVAILABILITY WINDOW CHECK
        if (member != null) {
            boolean isCovered = availabilitySlotRepository.hasCoveringActiveAvailabilitySlot(
                member.getId(),
                request.startTime(),
                request.endTime()
            );
            if (!isCovered) {
                throw new SchedulingConflictException(
                    "OUTSIDE_AVAILABILITY",
                    "Requested time interval [" + request.startTime() + " - " + request.endTime() + "] falls outside interviewer " + member.getName() + "'s registered active availability slots"
                );
            }
        }

        // 7. OVERLAP CONFLICT CHECKS (Half-Open Intervals [start, end))
        // Rule: Overlaps when (start1 < end2 && end1 > start2)
        // 7a. Room conflict
        List<InterviewAllocation> roomConflicts = allocationRepository.findOverlappingRoomAllocations(
            request.roomId(),
            request.startTime(),
            request.endTime(),
            null
        );
        if (!roomConflicts.isEmpty()) {
            InterviewAllocation c = roomConflicts.get(0);
            throw new SchedulingConflictException(
                "ROOM_CONFLICT",
                "Room '" + room.getName() + "' is already allocated between " + c.getStartTime() + " and " + c.getEndTime()
            );
        }

        // 7b. Student conflict (across any drive/round/room)
        List<InterviewAllocation> studentConflicts = allocationRepository.findOverlappingStudentAllocations(
            request.studentId(),
            request.startTime(),
            request.endTime(),
            null
        );
        if (!studentConflicts.isEmpty()) {
            InterviewAllocation c = studentConflicts.get(0);
            throw new SchedulingConflictException(
                "STUDENT_CONFLICT",
                "Student " + student.getEmail() + " is already scheduled for an interview between " + c.getStartTime() + " and " + c.getEndTime()
            );
        }

        // 7c. Interviewer / Panel Member conflict
        if (member != null) {
            List<InterviewAllocation> memberConflicts = allocationRepository.findOverlappingMemberAllocations(
                member.getId(),
                request.startTime(),
                request.endTime(),
                null
            );
            if (!memberConflicts.isEmpty()) {
                InterviewAllocation c = memberConflicts.get(0);
                throw new SchedulingConflictException(
                    "PANEL_MEMBER_CONFLICT",
                    "Interviewer " + member.getName() + " is already scheduled for an interview between " + c.getStartTime() + " and " + c.getEndTime()
                );
            }
        }

        // 8. PERSIST ALLOCATION
        InterviewAllocation allocation = new InterviewAllocation(
            drive,
            round,
            application,
            student,
            panel,
            member,
            room,
            request.startTime(),
            request.endTime(),
            request.notes() != null ? request.notes().trim() : null,
            tpo
        );

        InterviewAllocation saved = allocationRepository.save(allocation);
        log.info("Successfully scheduled interview allocation id={} for student={} in room={} at [{}-{}]",
            saved.getId(), student.getEmail(), room.getName(), saved.getStartTime(), saved.getEndTime());

        return mapToResponse(saved);
    }

    /**
     * Non-mutating conflict preview call for TPO UI prior to committing an allocation.
     */
    @Transactional(readOnly = true)
    public ConflictCheckResponse checkConflict(ConflictCheckRequest request) {
        validateTimeOrder(request.startTime(), request.endTime());
        List<String> details = new ArrayList<>();

        // Room check
        InterviewRoom room = roomRepository.findById(request.roomId()).orElse(null);
        if (room == null || !room.isActive()) {
            return ConflictCheckResponse.conflict(
                "RESOURCE_INACTIVE",
                "Selected room is inactive or does not exist",
                List.of("Room ID: " + request.roomId())
            );
        }

        List<InterviewAllocation> roomConflicts = allocationRepository.findOverlappingRoomAllocations(
            request.roomId(),
            request.startTime(),
            request.endTime(),
            request.excludeAllocationId()
        );
        if (!roomConflicts.isEmpty()) {
            InterviewAllocation c = roomConflicts.get(0);
            details.add("Room '" + room.getName() + "' booked from " + c.getStartTime() + " to " + c.getEndTime());
            return ConflictCheckResponse.conflict("ROOM_CONFLICT", "Room conflict detected", details);
        }

        // Student check
        User student = userRepository.findById(request.studentId()).orElse(null);
        if (student == null) {
            return ConflictCheckResponse.conflict("STUDENT_NOT_FOUND", "Student not found", List.of());
        }

        List<InterviewAllocation> studentConflicts = allocationRepository.findOverlappingStudentAllocations(
            request.studentId(),
            request.startTime(),
            request.endTime(),
            request.excludeAllocationId()
        );
        if (!studentConflicts.isEmpty()) {
            InterviewAllocation c = studentConflicts.get(0);
            details.add("Student has another interview from " + c.getStartTime() + " to " + c.getEndTime());
            return ConflictCheckResponse.conflict("STUDENT_CONFLICT", "Student conflict detected", details);
        }

        // Panel & Member check
        if (request.panelMemberId() != null) {
            InterviewPanelMember member = panelMemberRepository.findById(request.panelMemberId()).orElse(null);
            if (member == null || !member.isActive()) {
                return ConflictCheckResponse.conflict("RESOURCE_INACTIVE", "Selected interviewer is inactive or not found", List.of());
            }

            boolean isCovered = availabilitySlotRepository.hasCoveringActiveAvailabilitySlot(
                request.panelMemberId(),
                request.startTime(),
                request.endTime()
            );
            if (!isCovered) {
                details.add("Interviewer " + member.getName() + " has no registered availability covering [" + request.startTime() + " - " + request.endTime() + "]");
                return ConflictCheckResponse.conflict("OUTSIDE_AVAILABILITY", "Interviewer not available at requested time", details);
            }

            List<InterviewAllocation> memberConflicts = allocationRepository.findOverlappingMemberAllocations(
                request.panelMemberId(),
                request.startTime(),
                request.endTime(),
                request.excludeAllocationId()
            );
            if (!memberConflicts.isEmpty()) {
                InterviewAllocation c = memberConflicts.get(0);
                details.add("Interviewer " + member.getName() + " has another interview from " + c.getStartTime() + " to " + c.getEndTime());
                return ConflictCheckResponse.conflict("PANEL_MEMBER_CONFLICT", "Interviewer conflict detected", details);
            }
        }

        return ConflictCheckResponse.ok();
    }

    @Transactional(readOnly = true)
    public List<AllocationResponse> getAllocationsForRound(Long roundId) {
        return allocationRepository.findByRoundIdWithDetails(roundId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<AllocationResponse> getAllocationsForDrive(Long driveId) {
        return allocationRepository.findByDriveIdWithDetails(driveId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public AllocationResponse getAllocation(Long allocationId) {
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));
        return mapToResponse(alloc);
    }

    @Transactional
    public AllocationResponse updateAllocation(Long allocationId, UpdateAllocationRequest request, String tpoEmail) {
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if ("COMPLETED".equals(alloc.getStatus())) {
            throw new IllegalStateException("Cannot modify an already completed allocation");
        }

        LocalDateTime newStart = request.startTime() != null ? request.startTime() : alloc.getStartTime();
        LocalDateTime newEnd = request.endTime() != null ? request.endTime() : alloc.getEndTime();
        validateTimeOrder(newStart, newEnd);

        Long roomId = request.roomId() != null ? request.roomId() : alloc.getRoom().getId();
        Long panelId = request.panelId() != null ? request.panelId() : alloc.getPanel().getId();
        Long memberId = request.panelMemberId() != null ? request.panelMemberId() : (alloc.getPanelMember() != null ? alloc.getPanelMember().getId() : null);

        // Lock shared resources in canonical order
        InterviewRoom room = roomRepository.findByIdForUpdate(roomId)
            .orElseThrow(() -> new IllegalArgumentException("Room not found: " + roomId));
        InterviewPanel panel = panelRepository.findByIdForUpdate(panelId)
            .orElseThrow(() -> new IllegalArgumentException("Panel not found: " + panelId));
        InterviewPanelMember member = null;
        if (memberId != null) {
            member = panelMemberRepository.findByIdForUpdate(memberId)
                .orElseThrow(() -> new IllegalArgumentException("Panel member not found: " + memberId));
        }
        User student = userRepository.findByIdForUpdate(alloc.getStudent().getId())
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        // Overlap checks excluding current allocation
        List<InterviewAllocation> roomConflicts = allocationRepository.findOverlappingRoomAllocations(roomId, newStart, newEnd, allocationId);
        if (!roomConflicts.isEmpty()) {
            throw new SchedulingConflictException("ROOM_CONFLICT", "Room '" + room.getName() + "' is already allocated for the updated interval");
        }

        List<InterviewAllocation> studentConflicts = allocationRepository.findOverlappingStudentAllocations(student.getId(), newStart, newEnd, allocationId);
        if (!studentConflicts.isEmpty()) {
            throw new SchedulingConflictException("STUDENT_CONFLICT", "Student " + student.getEmail() + " is already scheduled for another interview");
        }

        if (member != null) {
            boolean isCovered = availabilitySlotRepository.hasCoveringActiveAvailabilitySlot(member.getId(), newStart, newEnd);
            if (!isCovered) {
                throw new SchedulingConflictException("OUTSIDE_AVAILABILITY", "Updated time falls outside interviewer " + member.getName() + "'s registered availability");
            }
            List<InterviewAllocation> memberConflicts = allocationRepository.findOverlappingMemberAllocations(member.getId(), newStart, newEnd, allocationId);
            if (!memberConflicts.isEmpty()) {
                throw new SchedulingConflictException("PANEL_MEMBER_CONFLICT", "Interviewer " + member.getName() + " is already scheduled for another interview");
            }
        }

        alloc.setRoom(room);
        alloc.setPanel(panel);
        alloc.setPanelMember(member);
        alloc.setStartTime(newStart);
        alloc.setEndTime(newEnd);
        if (request.status() != null && !request.status().isBlank()) {
            alloc.setStatus(request.status().trim().toUpperCase());
        }
        if (request.notes() != null) {
            alloc.setNotes(request.notes().trim());
        }

        InterviewAllocation updated = allocationRepository.save(alloc);
        return mapToResponse(updated);
    }

    @Transactional
    public AllocationResponse cancelAllocation(Long allocationId, String reason, String tpoEmail) {
        String effectiveReason = reason != null && !reason.trim().isEmpty() ? reason.trim() : "Cancelled by TPO";
        return cancelAllocationWithReason(allocationId, effectiveReason, tpoEmail);
    }

    @Transactional
    public AllocationResponse cancelAllocationWithReason(Long allocationId, String reason, String tpoEmail) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Cancellation reason is mandatory");
        }

        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if ("CANCELLED".equals(alloc.getStatus())) {
            return mapToResponse(alloc);
        }

        User tpo = userRepository.findByEmail(tpoEmail)
            .orElse(alloc.getAllocatedBy());

        LocalDateTime prevStart = alloc.getStartTime();
        LocalDateTime prevEnd = alloc.getEndTime();
        InterviewRoom prevRoom = alloc.getRoom();
        InterviewPanelMember prevMember = alloc.getPanelMember();

        alloc.setStatus("CANCELLED");
        alloc.setCancellationReason(reason.trim());
        String cancelNote = "[CANCELLED by " + (tpoEmail != null ? tpoEmail : "TPO") + ": " + reason.trim() + "]";
        alloc.setNotes(alloc.getNotes() != null ? alloc.getNotes() + " " + cancelNote : cancelNote);

        InterviewAllocation updated = allocationRepository.save(alloc);

        // Record immutable audit history (T40)
        if (tpo != null) {
            InterviewAllocationHistory history = new InterviewAllocationHistory(
                updated,
                "CANCELLED",
                updated.getScheduleVersion(),
                prevStart, prevEnd,
                prevRoom.getId(), prevRoom.getName(),
                prevMember != null ? prevMember.getId() : null,
                prevMember != null ? prevMember.getName() : null,
                null, null, null, null, null, null,
                reason.trim(),
                tpo,
                tpoEmail
            );
            historyRepository.save(history);
        }

        // Send in-app notification to student
        InAppNotification notif = new InAppNotification(
            alloc.getStudent(),
            "Interview Cancelled: " + alloc.getRound().getName(),
            "Your interview for " + alloc.getRound().getName() + " scheduled at " + prevStart + " has been cancelled. Reason: " + reason.trim(),
            "INTERVIEW_CANCELLED"
        );
        notif.setStatus("ACCEPTED");
        notificationRepository.save(notif);

        log.info("Allocation id={} cancelled by {} with reason: {}", allocationId, tpoEmail, reason.trim());

        if (eventPublisher != null) {
            eventPublisher.publishEvent(LiveScheduleEvent.forSchedule(
                "SCHEDULE_CANCELLED",
                updated.getRound().getId(),
                updated.getId(),
                updated.getStudent().getId(),
                updated.getScheduleVersion()
            ));
        }

        return mapToResponse(updated);
    }

    @Transactional
    public AllocationResponse rescheduleAllocation(Long allocationId, RescheduleAllocationRequest request, String tpoEmail) {
        if (request.reason() == null || request.reason().trim().isEmpty()) {
            throw new IllegalArgumentException("Reschedule reason is mandatory");
        }
        validateTimeOrder(request.newStartTime(), request.newEndTime());

        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if ("CANCELLED".equals(alloc.getStatus())) {
            throw new IllegalArgumentException("Cannot reschedule a cancelled interview allocation");
        }

        User tpo = userRepository.findByEmail(tpoEmail)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found: " + tpoEmail));

        // Capture previous state
        LocalDateTime prevStart = alloc.getStartTime();
        LocalDateTime prevEnd = alloc.getEndTime();
        InterviewRoom prevRoom = alloc.getRoom();
        InterviewPanelMember prevMember = alloc.getPanelMember();
        int prevVersion = alloc.getScheduleVersion();

        Long targetRoomId = request.newRoomId() != null ? request.newRoomId() : prevRoom.getId();
        Long targetMemberId = request.newPanelMemberId() != null ? request.newPanelMemberId() : (prevMember != null ? prevMember.getId() : null);

        // Lock shared resources in canonical order (PESSIMISTIC_WRITE)
        InterviewRoom targetRoom = roomRepository.findByIdForUpdate(targetRoomId)
            .orElseThrow(() -> new IllegalArgumentException("Room not found: " + targetRoomId));
        if (!targetRoom.isActive()) {
            throw new SchedulingConflictException("RESOURCE_INACTIVE", "Room '" + targetRoom.getName() + "' is inactive");
        }

        InterviewPanel panel = panelRepository.findByIdForUpdate(alloc.getPanel().getId())
            .orElseThrow(() -> new IllegalArgumentException("Panel not found"));

        InterviewPanelMember targetMember = null;
        if (targetMemberId != null) {
            targetMember = panelMemberRepository.findByIdForUpdate(targetMemberId)
                .orElseThrow(() -> new IllegalArgumentException("Panel member not found: " + targetMemberId));
            if (!targetMember.isActive()) {
                throw new SchedulingConflictException("RESOURCE_INACTIVE", "Interviewer '" + targetMember.getName() + "' is inactive");
            }
        }

        User student = userRepository.findByIdForUpdate(alloc.getStudent().getId())
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        // Conflict checks on new interval
        List<InterviewAllocation> roomConflicts = allocationRepository.findOverlappingRoomAllocations(
            targetRoomId, request.newStartTime(), request.newEndTime(), allocationId
        );
        if (!roomConflicts.isEmpty()) {
            throw new SchedulingConflictException("ROOM_CONFLICT", "Room '" + targetRoom.getName() + "' is already allocated for the requested interval");
        }

        List<InterviewAllocation> studentConflicts = allocationRepository.findOverlappingStudentAllocations(
            student.getId(), request.newStartTime(), request.newEndTime(), allocationId
        );
        if (!studentConflicts.isEmpty()) {
            throw new SchedulingConflictException("STUDENT_CONFLICT", "Candidate " + student.getEmail() + " has an overlapping interview scheduled");
        }

        if (targetMember != null) {
            boolean isCovered = availabilitySlotRepository.hasCoveringActiveAvailabilitySlot(
                targetMember.getId(), request.newStartTime(), request.newEndTime()
            );
            if (!isCovered) {
                throw new SchedulingConflictException("OUTSIDE_AVAILABILITY", "Requested time falls outside interviewer " + targetMember.getName() + "'s registered availability");
            }
            List<InterviewAllocation> memberConflicts = allocationRepository.findOverlappingMemberAllocations(
                targetMember.getId(), request.newStartTime(), request.newEndTime(), allocationId
            );
            if (!memberConflicts.isEmpty()) {
                throw new SchedulingConflictException("PANEL_MEMBER_CONFLICT", "Interviewer " + targetMember.getName() + " has an overlapping interview scheduled");
            }
        }

        // Apply update
        int newVersion = prevVersion + 1;
        LocalDateTime now = LocalDateTime.now();

        alloc.setStartTime(request.newStartTime());
        alloc.setEndTime(request.newEndTime());
        alloc.setRoom(targetRoom);
        alloc.setPanelMember(targetMember);
        alloc.setScheduleVersion(newVersion);
        alloc.setRescheduledAt(now);

        InterviewAllocation updated = allocationRepository.save(alloc);

        // Record immutable history (T40)
        InterviewAllocationHistory history = new InterviewAllocationHistory(
            updated,
            "RESCHEDULED",
            newVersion,
            prevStart, prevEnd,
            prevRoom.getId(), prevRoom.getName(),
            prevMember != null ? prevMember.getId() : null,
            prevMember != null ? prevMember.getName() : null,
            request.newStartTime(), request.newEndTime(),
            targetRoom.getId(), targetRoom.getName(),
            targetMember != null ? targetMember.getId() : null,
            targetMember != null ? targetMember.getName() : null,
            request.reason().trim(),
            tpo,
            tpoEmail
        );
        historyRepository.save(history);

        // Notify student of reschedule
        InAppNotification notif = new InAppNotification(
            student,
            "Interview Rescheduled: " + alloc.getRound().getName(),
            "Your interview for " + alloc.getRound().getName() + " has been rescheduled to " + request.newStartTime() + " in " + targetRoom.getName() + ". Reason: " + request.reason().trim() + ". Please acknowledge the updated schedule.",
            "INTERVIEW_RESCHEDULED"
        );
        notif.setStatus("ACCEPTED");
        notificationRepository.save(notif);

        // Enqueue fresh reminder for the new version
        if (jobQueueService != null) {
            try {
                String payload = objectMapper.writeValueAsString(Map.of(
                    "allocationId", updated.getId(),
                    "studentId", student.getId(),
                    "scheduleVersion", newVersion,
                    "roundName", alloc.getRound().getName(),
                    "companyName", alloc.getDrive().getCompany() != null ? alloc.getDrive().getCompany().getName() : alloc.getDrive().getTitle(),
                    "startTime", updated.getStartTime().toString(),
                    "endTime", updated.getEndTime().toString()
                ));
                LocalDateTime reminderTime = updated.getStartTime().minusHours(1);
                Instant runAfter = reminderTime.isAfter(LocalDateTime.now())
                    ? reminderTime.atZone(ZoneId.systemDefault()).toInstant()
                    : Instant.now();
                jobQueueService.enqueueAfterCommit("REMINDER", payload, runAfter);
            } catch (Exception ex) {
                log.error("Failed to enqueue reminder for rescheduled allocation {}: {}", updated.getId(), ex.getMessage());
            }
        }

        log.info("Allocation id={} rescheduled to v{} by {}", allocationId, newVersion, tpoEmail);

        if (eventPublisher != null) {
            eventPublisher.publishEvent(LiveScheduleEvent.forSchedule(
                "SCHEDULE_RESCHEDULED",
                updated.getRound().getId(),
                updated.getId(),
                updated.getStudent().getId(),
                updated.getScheduleVersion()
            ));
        }

        return mapToResponse(updated);
    }

    @Transactional
    public PublishScheduleResponse publishSchedule(Long roundId, PublishScheduleRequest request, String tpoEmail) {
        DriveRound round = driveRoundRepository.findById(roundId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found: " + roundId));

        User tpo = userRepository.findByEmail(tpoEmail)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found: " + tpoEmail));

        // Fetch all active scheduled allocations for the round
        List<InterviewAllocation> scheduledAllocations = allocationRepository.findScheduledByRoundIdWithDetails(roundId);
        if (scheduledAllocations.isEmpty()) {
            throw new IllegalArgumentException("No scheduled interview allocations to publish for round: " + round.getName());
        }

        // =========================================================================
        // TRANSACTIONAL CONFLICT REVALIDATION (T39 Verification Checklist)
        // Check every allocation for current conflicts before allowing publication.
        // If ANY conflict is discovered, reject publication completely (atomic rollback).
        // =========================================================================
        List<String> conflicts = new ArrayList<>();
        for (InterviewAllocation alloc : scheduledAllocations) {
            // Check room active & overlaps
            if (!alloc.getRoom().isActive()) {
                conflicts.add("Room '" + alloc.getRoom().getName() + "' for candidate " + alloc.getStudent().getEmail() + " is inactive");
            }
            List<InterviewAllocation> roomConflicts = allocationRepository.findOverlappingRoomAllocations(
                alloc.getRoom().getId(), alloc.getStartTime(), alloc.getEndTime(), alloc.getId()
            );
            if (!roomConflicts.isEmpty()) {
                conflicts.add("Room '" + alloc.getRoom().getName() + "' has an overlapping allocation between " + alloc.getStartTime() + " and " + alloc.getEndTime());
            }

            // Check student overlaps
            List<InterviewAllocation> studentConflicts = allocationRepository.findOverlappingStudentAllocations(
                alloc.getStudent().getId(), alloc.getStartTime(), alloc.getEndTime(), alloc.getId()
            );
            if (!studentConflicts.isEmpty()) {
                conflicts.add("Candidate " + alloc.getStudent().getEmail() + " has a concurrent interview scheduled");
            }

            // Check panel member active & availability
            if (alloc.getPanelMember() != null) {
                if (!alloc.getPanelMember().isActive()) {
                    conflicts.add("Interviewer " + alloc.getPanelMember().getName() + " is inactive");
                }
                boolean isCovered = availabilitySlotRepository.hasCoveringActiveAvailabilitySlot(
                    alloc.getPanelMember().getId(), alloc.getStartTime(), alloc.getEndTime()
                );
                if (!isCovered) {
                    conflicts.add("Interviewer " + alloc.getPanelMember().getName() + " does not have registered availability covering [" + alloc.getStartTime() + " - " + alloc.getEndTime() + "]");
                }
                List<InterviewAllocation> memberConflicts = allocationRepository.findOverlappingMemberAllocations(
                    alloc.getPanelMember().getId(), alloc.getStartTime(), alloc.getEndTime(), alloc.getId()
                );
                if (!memberConflicts.isEmpty()) {
                    conflicts.add("Interviewer " + alloc.getPanelMember().getName() + " has an overlapping interview scheduled");
                }
            }
        }

        if (!conflicts.isEmpty()) {
            throw new SchedulingConflictException("PUBLISH_CONFLICT", "Schedule publication rejected due to scheduling conflicts:\n" + String.join("\n", conflicts));
        }

        // Determine new schedule version
        int latestVersion = publishedVersionRepository.findTopByRound_IdOrderByScheduleVersionDesc(roundId)
            .map(PublishedScheduleVersion::getScheduleVersion)
            .orElse(0);
        int newVersion = latestVersion + 1;

        LocalDateTime now = LocalDateTime.now();
        String notes = request != null && request.notes() != null ? request.notes().trim() : null;

        // Update allocations and write history
        for (InterviewAllocation alloc : scheduledAllocations) {
            alloc.setPublished(true);
            alloc.setScheduleVersion(newVersion);
            allocationRepository.save(alloc);

            InterviewAllocationHistory history = new InterviewAllocationHistory(
                alloc,
                "PUBLISHED",
                newVersion,
                null, null, null, null, null, null,
                alloc.getStartTime(), alloc.getEndTime(),
                alloc.getRoom().getId(), alloc.getRoom().getName(),
                alloc.getPanelMember() != null ? alloc.getPanelMember().getId() : null,
                alloc.getPanelMember() != null ? alloc.getPanelMember().getName() : null,
                notes != null ? notes : "Round schedule publication (version " + newVersion + ")",
                tpo,
                tpoEmail
            );
            historyRepository.save(history);

            // In-app notification to candidate
            String companyName = round.getDrive().getCompany() != null ? round.getDrive().getCompany().getName() : round.getDrive().getTitle();
            InAppNotification notif = new InAppNotification(
                alloc.getStudent(),
                "Interview Schedule Published: " + round.getName(),
                "Your interview for " + round.getName() + " (" + companyName + ") has been published for " + alloc.getStartTime() + " in " + alloc.getRoom().getName() + ". Please review and acknowledge your slot.",
                "INTERVIEW_SCHEDULE"
            );
            notif.setStatus("ACCEPTED");
            notificationRepository.save(notif);

            // Enqueue background reminder job (T39)
            if (jobQueueService != null) {
                try {
                    String payload = objectMapper.writeValueAsString(Map.of(
                        "allocationId", alloc.getId(),
                        "studentId", alloc.getStudent().getId(),
                        "scheduleVersion", newVersion,
                        "roundName", round.getName(),
                        "companyName", companyName,
                        "startTime", alloc.getStartTime().toString(),
                        "endTime", alloc.getEndTime().toString()
                    ));
                    LocalDateTime reminderTime = alloc.getStartTime().minusHours(1);
                    Instant runAfter = reminderTime.isAfter(LocalDateTime.now())
                        ? reminderTime.atZone(ZoneId.systemDefault()).toInstant()
                        : Instant.now();
                    jobQueueService.enqueueAfterCommit("REMINDER", payload, runAfter);
                } catch (Exception ex) {
                    log.error("Failed to enqueue reminder for allocation {}: {}", alloc.getId(), ex.getMessage());
                }
            }
        }

        // Persist PublishedScheduleVersion record
        PublishedScheduleVersion versionRecord = new PublishedScheduleVersion(
            round,
            newVersion,
            tpo,
            now,
            scheduledAllocations.size(),
            notes
        );
        publishedVersionRepository.save(versionRecord);

        log.info("Successfully published schedule version {} for round id={} with {} allocations by {}",
            newVersion, roundId, scheduledAllocations.size(), tpoEmail);

        if (eventPublisher != null) {
            eventPublisher.publishEvent(LiveScheduleEvent.forSchedule(
                "SCHEDULE_PUBLISHED",
                roundId,
                null,
                null,
                newVersion
            ));
        }

        return new PublishScheduleResponse(
            roundId,
            newVersion,
            scheduledAllocations.size(),
            now,
            notes
        );
    }

    @Transactional
    public ScheduleAcknowledgementResponse acknowledgeSchedule(
        Long allocationId,
        Long studentUserId,
        String ipAddress,
        String userAgent
    ) {
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if (!alloc.getStudent().getId().equals(studentUserId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                "You are not authorized to acknowledge another student's schedule"
            );
        }

        if (!alloc.isPublished()) {
            throw new IllegalArgumentException("Cannot acknowledge an unpublished schedule draft");
        }

        if (!"SCHEDULED".equalsIgnoreCase(alloc.getStatus())) {
            throw new IllegalArgumentException("Cannot acknowledge a " + alloc.getStatus() + " schedule slot");
        }

        User student = userRepository.findById(studentUserId)
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        int currentVersion = alloc.getScheduleVersion();

        Optional<ScheduleAcknowledgement> existing = acknowledgementRepository
            .findByStudent_IdAndAllocation_IdAndScheduleVersion(studentUserId, allocationId, currentVersion);

        if (existing.isPresent()) {
            ScheduleAcknowledgement ack = existing.get();
            return new ScheduleAcknowledgementResponse(
                allocationId,
                studentUserId,
                currentVersion,
                true,
                ack.getAcknowledgedAt()
            );
        }

        LocalDateTime now = LocalDateTime.now();
        ScheduleAcknowledgement acknowledgement = new ScheduleAcknowledgement(
            alloc,
            student,
            currentVersion,
            now,
            ipAddress,
            userAgent
        );
        acknowledgementRepository.save(acknowledgement);

        log.info("Student {} acknowledged allocation id={} version {}", student.getEmail(), allocationId, currentVersion);

        if (eventPublisher != null) {
            eventPublisher.publishEvent(LiveScheduleEvent.forSchedule(
                "SCHEDULE_ACKNOWLEDGED",
                alloc.getRound().getId(),
                allocationId,
                studentUserId,
                currentVersion
            ));
        }

        return new ScheduleAcknowledgementResponse(
            allocationId,
            studentUserId,
            currentVersion,
            true,
            now
        );
    }

    @Transactional
    public ScheduleAcknowledgementResponse acknowledgeSchedule(
        Long allocationId,
        String studentEmail,
        String ipAddress,
        String userAgent
    ) {
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentEmail));
        return acknowledgeSchedule(allocationId, student.getId(), ipAddress, userAgent);
    }

    @Transactional(readOnly = true)
    public List<AllocationHistoryResponse> getAllocationHistoryForStudent(Long allocationId, String studentEmail) {
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentEmail));

        if (!alloc.getStudent().getId().equals(student.getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                "You are not authorized to view another student's schedule history"
            );
        }

        return getAllocationHistory(allocationId);
    }

    @Transactional(readOnly = true)
    public List<AllocationHistoryResponse> getAllocationHistory(Long allocationId) {
        allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        return historyRepository.findByAllocationIdWithActor(allocationId).stream()
            .map(h -> new AllocationHistoryResponse(
                h.getId(),
                h.getAllocation().getId(),
                h.getActionType(),
                h.getScheduleVersion(),
                h.getPreviousStartTime(),
                h.getPreviousEndTime(),
                h.getPreviousRoomId(),
                h.getPreviousRoomName(),
                h.getPreviousMemberId(),
                h.getPreviousMemberName(),
                h.getNewStartTime(),
                h.getNewEndTime(),
                h.getNewRoomId(),
                h.getNewRoomName(),
                h.getNewMemberId(),
                h.getNewMemberName(),
                h.getReason(),
                h.getActorEmail() != null ? h.getActorEmail() : h.getActor().getEmail(),
                h.getCreatedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PublishedScheduleVersionResponse> getPublishedScheduleVersions(Long roundId) {
        return publishedVersionRepository.findByRoundIdWithPublishedBy(roundId).stream()
            .map(v -> new PublishedScheduleVersionResponse(
                v.getId(),
                v.getRound().getId(),
                v.getScheduleVersion(),
                v.getTotalAllocations(),
                v.getPublishedBy().getEmail(),
                v.getPublishedAt(),
                v.getNotes()
            ))
            .toList();
    }

    // =========================================================================
    // DAY 19: QUEUE, PROPOSALS, AND STUDENT PUBLISHED SCHEDULES (T37 + T38)
    // =========================================================================

    /**
     * T37: Returns the scheduling queue for a round containing all qualified candidates
     * and their current allocation status. Ordered deterministically.
     */
    @Transactional(readOnly = true)
    public List<ScheduleQueueParticipantResponse> getScheduleQueueForRound(Long roundId) {
        DriveRound round = driveRoundRepository.findById(roundId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found: " + roundId));
        Long driveId = round.getDrive().getId();

        Map<Long, DriveApplication> applicationByStudentId = applicationRepository
            .findByDrive_IdAndStatusNot(driveId, "WITHDRAWN")
            .stream()
            .collect(Collectors.toMap(
                app -> app.getStudent().getId(),
                Function.identity(),
                (existing, replacement) -> existing
            ));

        List<User> eligibleStudents;
        if (round.getRoundSequence() == 1) {
            eligibleStudents = applicationByStudentId.values().stream()
                .map(DriveApplication::getStudent)
                .toList();
        } else {
            DriveRound previousRound = driveRoundRepository
                .findByDrive_IdAndRoundSequence(driveId, round.getRoundSequence() - 1)
                .orElseThrow(() -> new IllegalStateException("Previous round not found for prerequisite verification"));

            List<DriveRoundResult> previousQualified = roundResultRepository
                .findByRound_IdAndStatus(previousRound.getId(), "QUALIFIED");

            eligibleStudents = previousQualified.stream()
                .map(DriveRoundResult::getStudent)
                .filter(u -> applicationByStudentId.containsKey(u.getId()))
                .toList();
        }

        List<InterviewAllocation> existingAllocations = allocationRepository.findByRound_Id(roundId);
        Map<Long, InterviewAllocation> allocationByStudentId = existingAllocations.stream()
            .filter(a -> !"CANCELLED".equals(a.getStatus()))
            .collect(Collectors.toMap(a -> a.getStudent().getId(), Function.identity(), (a, b) -> a));

        List<Long> studentIds = eligibleStudents.stream().map(User::getId).toList();
        Map<Long, StudentProfile> profileMap = studentIds.isEmpty() ? Map.of() :
            studentProfileRepository.findByUser_IdIn(studentIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity(), (a, b) -> a));

        Map<Long, AcademicRecord> academicMap = studentIds.isEmpty() ? Map.of() :
            academicRecordRepository.findByStudentProfile_User_IdIn(studentIds).stream()
                .collect(Collectors.toMap(ar -> ar.getStudentProfile().getUser().getId(), Function.identity(), (a, b) -> a));

        List<ScheduleQueueParticipantResponse> queue = new ArrayList<>();
        for (User student : eligibleStudents) {
            StudentProfile profile = profileMap.get(student.getId());
            AcademicRecord academic = academicMap.get(student.getId());
            InterviewAllocation alloc = allocationByStudentId.get(student.getId());

            String fullName = profile != null && profile.getFullName() != null ? profile.getFullName() : student.getEmail();
            String rollNumber = profile != null ? profile.getRollNumber() : null;
            String branch = profile != null ? profile.getBranch() : null;
            Double cgpa = academic != null && academic.getCgpa() != null ? academic.getCgpa().doubleValue() : null;

            boolean isAllocated = alloc != null;
            Long allocationId = alloc != null ? alloc.getId() : null;
            String allocationStatus = alloc != null ? alloc.getStatus() : "UNSCHEDULED";
            String proposalStatus = alloc != null ? alloc.getProposalStatus() : null;
            LocalDateTime startTime = alloc != null ? alloc.getStartTime() : null;
            LocalDateTime endTime = alloc != null ? alloc.getEndTime() : null;
            Long roomId = alloc != null ? alloc.getRoom().getId() : null;
            String roomName = alloc != null ? alloc.getRoom().getName() : null;
            Long panelId = alloc != null ? alloc.getPanel().getId() : null;
            String panelName = alloc != null ? alloc.getPanel().getName() : null;
            Long panelMemberId = alloc != null && alloc.getPanelMember() != null ? alloc.getPanelMember().getId() : null;
            String panelMemberName = alloc != null && alloc.getPanelMember() != null ? alloc.getPanelMember().getName() : null;
            String generatedBy = alloc != null ? alloc.getGeneratedBy() : null;

            queue.add(new ScheduleQueueParticipantResponse(
                student.getId(),
                fullName,
                rollNumber,
                branch,
                student.getEmail(),
                cgpa,
                isAllocated,
                allocationId,
                allocationStatus,
                proposalStatus,
                startTime,
                endTime,
                roomId,
                roomName,
                panelId,
                panelName,
                panelMemberId,
                panelMemberName,
                generatedBy
            ));
        }

        queue.sort(Comparator
            .comparing((ScheduleQueueParticipantResponse q) -> q.rollNumber() != null ? q.rollNumber() : "")
            .thenComparing(ScheduleQueueParticipantResponse::studentId)
        );

        return queue;
    }

    /**
     * T38: Delegates deterministic proposal generation to DeterministicScheduleProposalService.
     */
    public ScheduleProposalResponse generateProposal(GenerateProposalRequest request, String tpoEmail) {
        return proposalService.generateProposal(request, tpoEmail);
    }

    /**
     * T38: Fetches all currently proposed slots for a round.
     */
    @Transactional(readOnly = true)
    public List<AllocationResponse> getProposalsForRound(Long roundId) {
        return allocationRepository.findProposalsByRoundIdWithDetails(roundId).stream()
            .map(this::mapToResponse)
            .toList();
    }

    /**
     * T38: Accepts a proposed interview slot, converting it to an active draft allocation.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AllocationResponse acceptProposal(Long allocationId, String tpoEmail) {
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if (!"PROPOSED".equals(alloc.getProposalStatus())) {
            throw new IllegalStateException("Allocation is not in PROPOSED state (current: " + alloc.getProposalStatus() + ")");
        }

        // Re-check for conflicting allocations before accepting
        List<InterviewAllocation> roomConflicts = allocationRepository.findOverlappingRoomAllocations(
            alloc.getRoom().getId(), alloc.getStartTime(), alloc.getEndTime(), alloc.getId());
        if (!roomConflicts.isEmpty()) {
            throw new SchedulingConflictException("ROOM_CONFLICT", "Room '" + alloc.getRoom().getName() + "' is already occupied during this time");
        }

        List<InterviewAllocation> studentConflicts = allocationRepository.findOverlappingStudentAllocations(
            alloc.getStudent().getId(), alloc.getStartTime(), alloc.getEndTime(), alloc.getId());
        if (!studentConflicts.isEmpty()) {
            throw new SchedulingConflictException("STUDENT_CONFLICT", "Student already has an interview during this time");
        }

        if (alloc.getPanelMember() != null) {
            List<InterviewAllocation> memberConflicts = allocationRepository.findOverlappingMemberAllocations(
                alloc.getPanelMember().getId(), alloc.getStartTime(), alloc.getEndTime(), alloc.getId());
            if (!memberConflicts.isEmpty()) {
                throw new SchedulingConflictException("PANEL_MEMBER_CONFLICT", "Interviewer is already scheduled during this time");
            }
        }

        alloc.setStatus("SCHEDULED");
        alloc.setProposalStatus("ACCEPTED");
        InterviewAllocation saved = allocationRepository.save(alloc);
        log.info("Proposal id={} accepted by {}", allocationId, tpoEmail);
        return mapToResponse(saved);
    }

    /**
     * T38: Accepts all proposed slots for a round.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<AllocationResponse> acceptAllProposals(Long roundId, String tpoEmail) {
        List<InterviewAllocation> proposals = allocationRepository.findProposalsByRoundIdWithDetails(roundId);
        List<AllocationResponse> accepted = new ArrayList<>();

        for (InterviewAllocation alloc : proposals) {
            alloc.setStatus("SCHEDULED");
            alloc.setProposalStatus("ACCEPTED");
            accepted.add(mapToResponse(allocationRepository.save(alloc)));
        }

        log.info("Accepted {} proposals for round id={} by {}", accepted.size(), roundId, tpoEmail);
        return accepted;
    }

    /**
     * T38: Rejects a proposed interview slot.
     */
    @Transactional
    public AllocationResponse rejectProposal(Long allocationId, String reason, String tpoEmail) {
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        alloc.setStatus("CANCELLED");
        alloc.setProposalStatus("REJECTED");
        String note = "[PROPOSAL REJECTED by " + (tpoEmail != null ? tpoEmail : "TPO") + (reason != null ? ": " + reason.trim() : "") + "]";
        alloc.setNotes(alloc.getNotes() != null ? alloc.getNotes() + " " + note : note);

        InterviewAllocation saved = allocationRepository.save(alloc);
        log.info("Proposal id={} rejected by {}", allocationId, tpoEmail);
        return mapToResponse(saved);
    }

    /**
     * T38: Clears/discards all unaccepted proposals for a round.
     */
    @Transactional
    public void clearProposalsForRound(Long roundId) {
        allocationRepository.deleteByRound_IdAndProposalStatus(roundId, "PROPOSED");
        log.info("Cleared all unaccepted proposals for round id={}", roundId);
    }

    /**
     * T37: Student published schedules view. Draft allocations (isPublished = false) are strictly excluded!
     */
    @Transactional(readOnly = true)
    public List<StudentScheduleResponse> getPublishedSchedulesForStudent(String studentEmail) {
        return getPublishedSchedulesForStudent(studentEmail, 0, 50);
    }

    @Transactional(readOnly = true)
    public List<StudentScheduleResponse> getPublishedSchedulesForStudent(String studentEmail, int page, int size) {
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentEmail));

        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);

        List<InterviewAllocation> all = allocationRepository.findPublishedSchedulesForStudent(student.getId());
        int start = Math.min(boundedPage * boundedSize, all.size());
        int end = Math.min(start + boundedSize, all.size());

        return all.subList(start, end).stream()
            .map(this::mapToStudentScheduleResponse)
            .toList();
    }

    /**
     * T37: Student schedule for specific application. Draft allocations are strictly excluded!
     */
    @Transactional(readOnly = true)
    public List<StudentScheduleResponse> getPublishedSchedulesForApplication(Long applicationId, String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentEmail));

        DriveApplication app = applicationRepository.findById(applicationId)
            .orElseThrow(() -> new IllegalArgumentException("Application not found: " + applicationId));

        if (!app.getStudent().getId().equals(student.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Unauthorized to view schedule for this application");
        }

        return allocationRepository.findPublishedSchedulesForApplication(applicationId).stream()
            .map(this::mapToStudentScheduleResponse)
            .toList();
    }

    /**
     * T41: Returns a single published allocation entity for student calendar (.ics) generation.
     * Enforces ownership and publication check.
     */
    @Transactional(readOnly = true)
    public InterviewAllocation getPublishedAllocationForStudent(Long allocationId, String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentEmail));

        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if (!alloc.getStudent().getId().equals(student.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Unauthorized to access this interview allocation");
        }

        if (!alloc.isPublished()) {
            throw new IllegalArgumentException("Allocation is not yet published");
        }

        return alloc;
    }

    /**
     * T41: Returns all published allocation entities for student calendar (.ics) generation.
     */
    @Transactional(readOnly = true)
    public List<InterviewAllocation> getPublishedAllocationEntitiesForStudent(String studentEmail) {
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + studentEmail));

        return allocationRepository.findPublishedSchedulesForStudent(student.getId());
    }

    private StudentScheduleResponse mapToStudentScheduleResponse(InterviewAllocation a) {
        boolean isAck = false;
        LocalDateTime ackAt = null;
        if (acknowledgementRepository != null) {
            var ackOpt = acknowledgementRepository.findByStudent_IdAndAllocation_IdAndScheduleVersion(
                a.getStudent().getId(), a.getId(), a.getScheduleVersion()
            );
            if (ackOpt.isPresent()) {
                isAck = true;
                ackAt = ackOpt.get().getAcknowledgedAt();
            }
        }

        boolean isChanged = (a.getScheduleVersion() > 1 || a.getRescheduledAt() != null);
        String previousSlotSummary = null;
        if (isChanged && historyRepository != null) {
            var historyList = historyRepository.findByAllocation_IdOrderByCreatedAtDesc(a.getId());
            for (var h : historyList) {
                if ("RESCHEDULED".equals(h.getActionType()) && h.getPreviousStartTime() != null) {
                    previousSlotSummary = h.getPreviousStartTime() + " - " + h.getPreviousEndTime()
                        + (h.getPreviousRoomName() != null ? " (" + h.getPreviousRoomName() + ")" : "");
                    break;
                }
            }
        }

        return new StudentScheduleResponse(
            a.getId(),
            a.getDrive().getId(),
            a.getDrive().getTitle(),
            a.getDrive().getCompany() != null ? a.getDrive().getCompany().getName() : null,
            a.getRound().getId(),
            a.getRound().getName(),
            a.getRound().getRoundSequence(),
            a.getStartTime(),
            a.getEndTime(),
            a.getRoom().getName(),
            a.getRoom().getBuilding(),
            a.getPanel().getName(),
            a.getPanelMember() != null ? a.getPanelMember().getName() : null,
            a.getNotes(),
            a.getStatus(),
            isAck,
            ackAt,
            a.getScheduleVersion(),
            isChanged,
            a.getRescheduledAt(),
            a.getCancellationReason(),
            previousSlotSummary
        );
    }

    private void validateTimeOrder(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Interview start time and end time are required");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Interview start time must be strictly before end time");
        }
    }

    private AllocationResponse mapToResponse(InterviewAllocation a) {
        StudentProfile profile = studentProfileRepository.findByUser_Id(a.getStudent().getId()).orElse(null);
        int ackCount = 0;
        if (acknowledgementRepository != null) {
            ackCount = (int) acknowledgementRepository.countByAllocation_IdAndScheduleVersion(a.getId(), a.getScheduleVersion());
        }

        return new AllocationResponse(
            a.getId(),
            a.getDrive().getId(),
            a.getDrive().getTitle(),
            a.getRound().getId(),
            a.getRound().getName(),
            a.getRound().getRoundSequence(),
            a.getApplication().getId(),
            a.getStudent().getId(),
            profile != null && profile.getFullName() != null ? profile.getFullName() : a.getStudent().getEmail(),
            a.getStudent().getEmail(),
            profile != null ? profile.getRollNumber() : null,
            a.getPanel().getId(),
            a.getPanel().getName(),
            a.getPanelMember() != null ? a.getPanelMember().getId() : null,
            a.getPanelMember() != null ? a.getPanelMember().getName() : null,
            a.getPanelMember() != null ? a.getPanelMember().getEmail() : null,
            a.getRoom().getId(),
            a.getRoom().getName(),
            a.getRoom().getBuilding(),
            a.getRoom().getCapacity(),
            a.getStartTime(),
            a.getEndTime(),
            a.getStatus(),
            a.isPublished(),
            a.getScheduleVersion(),
            a.getGeneratedBy(),
            a.getProposalStatus(),
            a.getNotes(),
            a.getCreatedAt(),
            a.getUpdatedAt(),
            a.getCancellationReason(),
            a.getRescheduledAt(),
            ackCount
        );
    }
}
