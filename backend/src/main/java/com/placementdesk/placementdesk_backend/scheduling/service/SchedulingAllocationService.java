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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
    private final PlatformTransactionManager transactionManager;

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
        InterviewAllocation alloc = allocationRepository.findById(allocationId)
            .orElseThrow(() -> new IllegalArgumentException("Allocation not found: " + allocationId));

        if ("CANCELLED".equals(alloc.getStatus())) {
            return mapToResponse(alloc);
        }

        alloc.setStatus("CANCELLED");
        String cancelNote = "[CANCELLED by " + (tpoEmail != null ? tpoEmail : "TPO") + (reason != null ? ": " + reason.trim() : "") + "]";
        alloc.setNotes(alloc.getNotes() != null ? alloc.getNotes() + " " + cancelNote : cancelNote);

        InterviewAllocation updated = allocationRepository.save(alloc);
        log.info("Allocation id={} cancelled by {}", allocationId, tpoEmail);
        return mapToResponse(updated);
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
            a.getNotes(),
            a.getCreatedAt(),
            a.getUpdatedAt()
        );
    }
}
