package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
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
import com.placementdesk.placementdesk_backend.scheduling.dto.GenerateProposalRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleProposalResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.UnallocatedStudentInfo;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAvailabilitySlotRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelMemberRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewRoomRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeterministicScheduleProposalService {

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

    private static final int DEFAULT_SLOT_DURATION_MINUTES = 45;
    private static final int DEFAULT_BREAK_MINUTES = 15;

    private record TimeInterval(LocalDateTime start, LocalDateTime end) {
        boolean overlapsWith(LocalDateTime s, LocalDateTime e) {
            return this.start.isBefore(e) && this.end.isAfter(s);
        }
    }

    private record CandidateSlot(
        InterviewPanel panel,
        InterviewPanelMember member,
        LocalDateTime startTime,
        LocalDateTime endTime
    ) {}

    /**
     * Generates a deterministic interview schedule proposal for all unscheduled qualified candidates.
     * Guarantees that given the exact same database state, the algorithm produces the identical proposal.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ScheduleProposalResponse generateProposal(GenerateProposalRequest request, String tpoEmail) {
        DriveDraft drive = driveDraftRepository.findById(request.driveId())
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + request.driveId()));

        if ("CANCELLED".equals(drive.getStatus()) || "COMPLETED".equals(drive.getStatus())) {
            throw new IllegalStateException("Cannot generate schedule proposals for a " + drive.getStatus() + " drive");
        }

        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(request.roundId(), request.driveId())
            .orElseThrow(() -> new IllegalArgumentException("Round " + request.roundId() + " not found for drive " + request.driveId()));

        if (round.isResultsPublished()) {
            throw new IllegalStateException("Cannot generate schedule proposals for published round " + round.getRoundSequence());
        }

        User tpo = tpoEmail != null ? userRepository.findByEmail(tpoEmail).orElse(null) : null;

        // 1. Fetch eligible qualified students for this round
        Map<Long, DriveApplication> applicationByStudentId = applicationRepository
            .findByDrive_IdAndStatusNot(request.driveId(), "WITHDRAWN")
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
                .findByDrive_IdAndRoundSequence(request.driveId(), round.getRoundSequence() - 1)
                .orElseThrow(() -> new IllegalStateException("Previous round not found for prerequisite verification"));

            List<DriveRoundResult> previousQualified = roundResultRepository
                .findByRound_IdAndStatus(previousRound.getId(), "QUALIFIED");

            eligibleStudents = previousQualified.stream()
                .map(DriveRoundResult::getStudent)
                .filter(u -> applicationByStudentId.containsKey(u.getId()))
                .toList();
        }

        // 2. Filter out candidates who already have an active or proposed allocation in this round
        List<InterviewAllocation> existingRoundAllocations = allocationRepository.findByRound_Id(round.getId());
        Set<Long> alreadyScheduledStudentIds = existingRoundAllocations.stream()
            .filter(a -> "SCHEDULED".equals(a.getStatus()) || "PROPOSED".equals(a.getStatus()))
            .map(a -> a.getStudent().getId())
            .collect(Collectors.toSet());

        List<User> unscheduledCandidates = eligibleStudents.stream()
            .filter(u -> !alreadyScheduledStudentIds.contains(u.getId()))
            .toList();

        int totalCandidatesCount = eligibleStudents.size();
        if (unscheduledCandidates.isEmpty()) {
            return new ScheduleProposalResponse(
                drive.getId(),
                round.getId(),
                totalCandidatesCount,
                0,
                0,
                List.of(),
                List.of()
            );
        }

        // 3. Deterministic candidate sorting: by rollNumber ASC (nulls last), then student.id ASC
        List<Long> studentIds = unscheduledCandidates.stream().map(User::getId).toList();
        Map<Long, StudentProfile> profileMap = studentProfileRepository.findByUser_IdIn(studentIds).stream()
            .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity(), (a, b) -> a));

        List<User> sortedCandidates = new ArrayList<>(unscheduledCandidates);
        sortedCandidates.sort(Comparator
            .comparing((User u) -> {
                StudentProfile p = profileMap.get(u.getId());
                return (p != null && p.getRollNumber() != null) ? p.getRollNumber() : "";
            })
            .thenComparing(User::getId)
        );

        // 4. Fetch and deterministically sort rooms and panels
        List<InterviewRoom> availableRooms = roomRepository.findAll().stream()
            .filter(InterviewRoom::isActive)
            .filter(r -> request.preferredRoomIds() == null || request.preferredRoomIds().isEmpty() || request.preferredRoomIds().contains(r.getId()))
            .sorted(Comparator.comparing(InterviewRoom::getId))
            .toList();

        List<InterviewPanel> availablePanels = panelRepository.findByDriveIdAndIsActiveTrueOrderByNameAsc(drive.getId()).stream()
            .filter(p -> request.preferredPanelIds() == null || request.preferredPanelIds().isEmpty() || request.preferredPanelIds().contains(p.getId()))
            .sorted(Comparator.comparing(InterviewPanel::getId))
            .toList();

        // 5. Generate discrete candidate interview slots from interviewer availability
        int slotDuration = (request.slotDurationMinutes() != null && request.slotDurationMinutes() >= 15)
            ? request.slotDurationMinutes()
            : DEFAULT_SLOT_DURATION_MINUTES;

        int breakDuration = (request.breakMinutes() != null && request.breakMinutes() >= 0)
            ? request.breakMinutes()
            : DEFAULT_BREAK_MINUTES;

        int stepMinutes = slotDuration + breakDuration;

        List<CandidateSlot> candidateSlots = new ArrayList<>();
        for (InterviewPanel panel : availablePanels) {
            List<InterviewPanelMember> members = panelMemberRepository.findByPanelIdAndIsActiveTrueOrderByNameAsc(panel.getId()).stream()
                .sorted(Comparator.comparing(InterviewPanelMember::getId))
                .toList();

            for (InterviewPanelMember member : members) {
                List<InterviewAvailabilitySlot> slots = availabilitySlotRepository.findByPanelMemberIdAndIsActiveTrueOrderByStartTimeAsc(member.getId()).stream()
                    .sorted(Comparator.comparing(InterviewAvailabilitySlot::getStartTime).thenComparing(InterviewAvailabilitySlot::getId))
                    .toList();

                for (InterviewAvailabilitySlot slot : slots) {
                    LocalDateTime current = slot.getStartTime();
                    LocalDateTime slotEnd = slot.getEndTime();

                    if (request.windowStart() != null && current.isBefore(request.windowStart())) {
                        current = request.windowStart();
                    }
                    if (request.windowEnd() != null && slotEnd.isAfter(request.windowEnd())) {
                        slotEnd = request.windowEnd();
                    }

                    while (!current.plusMinutes(slotDuration).isAfter(slotEnd)) {
                        candidateSlots.add(new CandidateSlot(panel, member, current, current.plusMinutes(slotDuration)));
                        current = current.plusMinutes(stepMinutes);
                    }
                }
            }
        }

        // Sort candidate slots deterministically: startTime ASC, panelId ASC, memberId ASC
        candidateSlots.sort(Comparator
            .comparing(CandidateSlot::startTime)
            .thenComparing(cs -> cs.panel().getId())
            .thenComparing(cs -> cs.member().getId())
        );

        // 6. Preload existing scheduled intervals to respect manual / existing bookings
        Map<Long, List<TimeInterval>> roomBookings = new HashMap<>();
        Map<Long, List<TimeInterval>> memberBookings = new HashMap<>();
        Map<Long, List<TimeInterval>> studentBookings = new HashMap<>();

        List<InterviewAllocation> activeAllocations = allocationRepository.findAll().stream()
            .filter(a -> "SCHEDULED".equals(a.getStatus()) || "PROPOSED".equals(a.getStatus()))
            .toList();

        for (InterviewAllocation a : activeAllocations) {
            TimeInterval interval = new TimeInterval(a.getStartTime(), a.getEndTime());
            roomBookings.computeIfAbsent(a.getRoom().getId(), k -> new ArrayList<>()).add(interval);
            if (a.getPanelMember() != null) {
                memberBookings.computeIfAbsent(a.getPanelMember().getId(), k -> new ArrayList<>()).add(interval);
            }
            studentBookings.computeIfAbsent(a.getStudent().getId(), k -> new ArrayList<>()).add(interval);
        }

        // 7. Deterministic allocation matching engine
        List<InterviewAllocation> proposedAllocations = new ArrayList<>();
        List<UnallocatedStudentInfo> unallocatedStudents = new ArrayList<>();

        for (User student : sortedCandidates) {
            DriveApplication app = applicationByStudentId.get(student.getId());
            StudentProfile profile = profileMap.get(student.getId());
            String fullName = profile != null && profile.getFullName() != null ? profile.getFullName() : student.getEmail();
            String rollNumber = profile != null ? profile.getRollNumber() : null;

            boolean matched = false;

            if (candidateSlots.isEmpty()) {
                unallocatedStudents.add(new UnallocatedStudentInfo(
                    student.getId(),
                    fullName,
                    rollNumber,
                    student.getEmail(),
                    "NO_INTERVIEWER_AVAILABILITY",
                    "No interviewer availability slots defined within the requested scheduling window"
                ));
                continue;
            }

            if (availableRooms.isEmpty()) {
                unallocatedStudents.add(new UnallocatedStudentInfo(
                    student.getId(),
                    fullName,
                    rollNumber,
                    student.getEmail(),
                    "NO_ROOMS_AVAILABLE",
                    "No active interview rooms available for scheduling"
                ));
                continue;
            }

            for (CandidateSlot candidateSlot : candidateSlots) {
                LocalDateTime start = candidateSlot.startTime();
                LocalDateTime end = candidateSlot.endTime();

                // Check interviewer free
                List<TimeInterval> memberOccupied = memberBookings.getOrDefault(candidateSlot.member().getId(), List.of());
                boolean memberFree = memberOccupied.stream().noneMatch(ti -> ti.overlapsWith(start, end));
                if (!memberFree) {
                    continue;
                }

                // Check student free
                List<TimeInterval> studentOccupied = studentBookings.getOrDefault(student.getId(), List.of());
                boolean studentFree = studentOccupied.stream().noneMatch(ti -> ti.overlapsWith(start, end));
                if (!studentFree) {
                    continue;
                }

                // Find first free room deterministically from sorted rooms
                InterviewRoom matchedRoom = null;
                for (InterviewRoom room : availableRooms) {
                    List<TimeInterval> roomOccupied = roomBookings.getOrDefault(room.getId(), List.of());
                    boolean roomFree = roomOccupied.stream().noneMatch(ti -> ti.overlapsWith(start, end));
                    if (roomFree) {
                        matchedRoom = room;
                        break;
                    }
                }

                if (matchedRoom != null) {
                    // Match found!
                    TimeInterval bookedInterval = new TimeInterval(start, end);
                    roomBookings.computeIfAbsent(matchedRoom.getId(), k -> new ArrayList<>()).add(bookedInterval);
                    memberBookings.computeIfAbsent(candidateSlot.member().getId(), k -> new ArrayList<>()).add(bookedInterval);
                    studentBookings.computeIfAbsent(student.getId(), k -> new ArrayList<>()).add(bookedInterval);

                    InterviewAllocation allocation = new InterviewAllocation(
                        drive,
                        round,
                        app,
                        student,
                        candidateSlot.panel(),
                        candidateSlot.member(),
                        matchedRoom,
                        start,
                        end,
                        "PROPOSED",
                        "SYSTEM_PROPOSAL",
                        "PROPOSED",
                        "Deterministic schedule proposal generated by system",
                        tpo
                    );

                    proposedAllocations.add(allocation);
                    matched = true;
                    break;
                }
            }

            if (!matched) {
                unallocatedStudents.add(new UnallocatedStudentInfo(
                    student.getId(),
                    fullName,
                    rollNumber,
                    student.getEmail(),
                    "CAPACITY_EXHAUSTED",
                    "All matching interviewer or room slots are already occupied during candidate availability"
                ));
            }
        }

        // 8. Persist proposed allocations
        List<InterviewAllocation> savedProposals = allocationRepository.saveAll(proposedAllocations);
        log.info("Generated deterministic schedule proposal: driveId={}, roundId={}, proposed={}, unallocated={}",
            drive.getId(), round.getId(), savedProposals.size(), unallocatedStudents.size());

        List<AllocationResponse> proposedResponses = savedProposals.stream()
            .map(this::mapToResponse)
            .toList();

        return new ScheduleProposalResponse(
            drive.getId(),
            round.getId(),
            totalCandidatesCount,
            proposedResponses.size(),
            unallocatedStudents.size(),
            proposedResponses,
            unallocatedStudents
        );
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
            a.isPublished(),
            a.getScheduleVersion(),
            a.getGeneratedBy(),
            a.getProposalStatus(),
            a.getNotes(),
            a.getCreatedAt(),
            a.getUpdatedAt()
        );
    }
}
