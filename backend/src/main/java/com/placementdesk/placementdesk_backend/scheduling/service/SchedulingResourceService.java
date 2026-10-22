package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.AddPanelMemberRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.AvailabilitySlotResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAvailabilitySlotRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreatePanelRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateRoomRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PanelMemberResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PanelResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.RoomResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateAvailabilitySlotRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdatePanelMemberRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdatePanelRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateRoomRequest;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAvailabilitySlotRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelMemberRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewRoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class SchedulingResourceService {

    private final InterviewRoomRepository roomRepository;
    private final InterviewPanelRepository panelRepository;
    private final InterviewPanelMemberRepository memberRepository;
    private final InterviewAvailabilitySlotRepository slotRepository;
    private final DriveDraftRepository driveDraftRepository;
    private final DriveRoundRepository driveRoundRepository;
    private final UserRepository userRepository;

    public SchedulingResourceService(
        InterviewRoomRepository roomRepository,
        InterviewPanelRepository panelRepository,
        InterviewPanelMemberRepository memberRepository,
        InterviewAvailabilitySlotRepository slotRepository,
        DriveDraftRepository driveDraftRepository,
        DriveRoundRepository driveRoundRepository,
        UserRepository userRepository
    ) {
        this.roomRepository = roomRepository;
        this.panelRepository = panelRepository;
        this.memberRepository = memberRepository;
        this.slotRepository = slotRepository;
        this.driveDraftRepository = driveDraftRepository;
        this.driveRoundRepository = driveRoundRepository;
        this.userRepository = userRepository;
    }

    // =========================================================================
    // ROOM MANAGEMENT
    // =========================================================================

    public RoomResponse createRoom(CreateRoomRequest request) {
        if (roomRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new IllegalArgumentException("Room with name '" + request.name().trim() + "' already exists");
        }
        if (request.capacity() == null || request.capacity() < 1) {
            throw new IllegalArgumentException("Room capacity must be at least 1");
        }

        InterviewRoom room = new InterviewRoom(
            request.name().trim(),
            request.building() != null ? request.building().trim() : null,
            request.locationDetail() != null ? request.locationDetail().trim() : null,
            request.capacity(),
            request.notes()
        );

        InterviewRoom saved = roomRepository.save(room);
        return mapToRoomResponse(saved);
    }

    public RoomResponse updateRoom(Long roomId, UpdateRoomRequest request) {
        InterviewRoom room = roomRepository.findById(roomId)
            .orElseThrow(() -> new IllegalArgumentException("Room not found: " + roomId));

        if (roomRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), roomId)) {
            throw new IllegalArgumentException("Another room with name '" + request.name().trim() + "' already exists");
        }
        if (request.capacity() == null || request.capacity() < 1) {
            throw new IllegalArgumentException("Room capacity must be at least 1");
        }

        room.setName(request.name().trim());
        room.setBuilding(request.building() != null ? request.building().trim() : null);
        room.setLocationDetail(request.locationDetail() != null ? request.locationDetail().trim() : null);
        room.setCapacity(request.capacity());
        room.setNotes(request.notes());
        if (request.isActive() != null) {
            room.setActive(request.isActive());
        }

        InterviewRoom saved = roomRepository.save(room);
        return mapToRoomResponse(saved);
    }

    public RoomResponse toggleRoomStatus(Long roomId, boolean active) {
        InterviewRoom room = roomRepository.findById(roomId)
            .orElseThrow(() -> new IllegalArgumentException("Room not found: " + roomId));
        room.setActive(active);
        return mapToRoomResponse(roomRepository.save(room));
    }

    @Transactional(readOnly = true)
    public RoomResponse getRoom(Long roomId) {
        InterviewRoom room = roomRepository.findById(roomId)
            .orElseThrow(() -> new IllegalArgumentException("Room not found: " + roomId));
        return mapToRoomResponse(room);
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> getAllRooms(boolean activeOnly) {
        List<InterviewRoom> rooms = activeOnly
            ? roomRepository.findByIsActiveTrueOrderByNameAsc()
            : roomRepository.findAllByOrderByNameAsc();
        return rooms.stream().map(this::mapToRoomResponse).toList();
    }

    // =========================================================================
    // PANEL MANAGEMENT
    // =========================================================================

    public PanelResponse createPanel(CreatePanelRequest request) {
        DriveDraft drive = null;
        if (request.driveId() != null) {
            drive = driveDraftRepository.findById(request.driveId())
                .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + request.driveId()));
        }

        DriveRound round = null;
        if (request.roundId() != null) {
            round = driveRoundRepository.findById(request.roundId())
                .orElseThrow(() -> new IllegalArgumentException("Drive round not found: " + request.roundId()));
            if (drive != null && !round.getDrive().getId().equals(drive.getId())) {
                throw new IllegalArgumentException("Drive round " + request.roundId() + " does not belong to drive " + drive.getId());
            }
        }

        InterviewPanel panel = new InterviewPanel(
            request.name().trim(),
            request.description(),
            drive,
            round
        );

        InterviewPanel saved = panelRepository.save(panel);
        return mapToPanelResponse(saved, true);
    }

    public PanelResponse updatePanel(Long panelId, UpdatePanelRequest request) {
        InterviewPanel panel = panelRepository.findById(panelId)
            .orElseThrow(() -> new IllegalArgumentException("Panel not found: " + panelId));

        DriveDraft drive = null;
        if (request.driveId() != null) {
            drive = driveDraftRepository.findById(request.driveId())
                .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + request.driveId()));
        }

        DriveRound round = null;
        if (request.roundId() != null) {
            round = driveRoundRepository.findById(request.roundId())
                .orElseThrow(() -> new IllegalArgumentException("Drive round not found: " + request.roundId()));
            if (drive != null && !round.getDrive().getId().equals(drive.getId())) {
                throw new IllegalArgumentException("Drive round " + request.roundId() + " does not belong to drive " + drive.getId());
            }
        }

        panel.setName(request.name().trim());
        panel.setDescription(request.description());
        panel.setDrive(drive);
        panel.setRound(round);
        if (request.isActive() != null) {
            panel.setActive(request.isActive());
        }

        InterviewPanel saved = panelRepository.save(panel);
        return mapToPanelResponse(saved, true);
    }

    public PanelResponse togglePanelStatus(Long panelId, boolean active) {
        InterviewPanel panel = panelRepository.findById(panelId)
            .orElseThrow(() -> new IllegalArgumentException("Panel not found: " + panelId));
        panel.setActive(active);
        return mapToPanelResponse(panelRepository.save(panel), true);
    }

    @Transactional(readOnly = true)
    public PanelResponse getPanel(Long panelId) {
        InterviewPanel panel = panelRepository.findById(panelId)
            .orElseThrow(() -> new IllegalArgumentException("Panel not found: " + panelId));
        return mapToPanelResponse(panel, true);
    }

    @Transactional(readOnly = true)
    public List<PanelResponse> getAllPanels(Long driveId, Long roundId, boolean activeOnly) {
        List<InterviewPanel> panels;
        if (roundId != null) {
            panels = activeOnly
                ? panelRepository.findByRoundIdAndIsActiveTrueOrderByNameAsc(roundId)
                : panelRepository.findByRoundIdOrderByNameAsc(roundId);
        } else if (driveId != null) {
            panels = activeOnly
                ? panelRepository.findByDriveIdAndIsActiveTrueOrderByNameAsc(driveId)
                : panelRepository.findByDriveIdOrderByNameAsc(driveId);
        } else {
            panels = activeOnly
                ? panelRepository.findByIsActiveTrueOrderByNameAsc()
                : panelRepository.findAllByOrderByNameAsc();
        }
        return panels.stream().map(p -> mapToPanelResponse(p, true)).toList();
    }

    // =========================================================================
    // PANEL MEMBER MANAGEMENT
    // =========================================================================

    public PanelMemberResponse addMemberToPanel(Long panelId, AddPanelMemberRequest request) {
        InterviewPanel panel = panelRepository.findById(panelId)
            .orElseThrow(() -> new IllegalArgumentException("Panel not found: " + panelId));

        if (!panel.isActive()) {
            throw new IllegalStateException("Cannot add members to an inactive panel");
        }

        String email = request.email().trim().toLowerCase();
        if (memberRepository.existsByPanelIdAndEmailIgnoreCase(panelId, email)) {
            throw new IllegalArgumentException("Member with email '" + email + "' is already assigned to this panel");
        }

        User user = null;
        if (request.userId() != null) {
            user = userRepository.findById(request.userId())
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + request.userId()));
        }

        InterviewPanelMember member = new InterviewPanelMember(
            panel,
            user,
            request.name().trim(),
            email,
            request.phone() != null ? request.phone().trim() : null,
            request.roleTitle() != null ? request.roleTitle().trim() : null
        );

        InterviewPanelMember saved = memberRepository.save(member);
        return mapToMemberResponse(saved);
    }

    public PanelMemberResponse updateMember(Long memberId, UpdatePanelMemberRequest request) {
        InterviewPanelMember member = memberRepository.findById(memberId)
            .orElseThrow(() -> new IllegalArgumentException("Panel member not found: " + memberId));

        String email = request.email().trim().toLowerCase();
        if (memberRepository.existsByPanelIdAndEmailIgnoreCaseAndIdNot(member.getPanel().getId(), email, memberId)) {
            throw new IllegalArgumentException("Another member on this panel already uses email '" + email + "'");
        }

        User user = null;
        if (request.userId() != null) {
            user = userRepository.findById(request.userId())
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + request.userId()));
        }

        if (Boolean.TRUE.equals(request.isActive()) && !member.getPanel().isActive()) {
            throw new IllegalStateException("Cannot activate a member of an inactive panel");
        }

        member.setName(request.name().trim());
        member.setEmail(email);
        member.setPhone(request.phone() != null ? request.phone().trim() : null);
        member.setRoleTitle(request.roleTitle() != null ? request.roleTitle().trim() : null);
        member.setUser(user);
        if (request.isActive() != null) {
            member.setActive(request.isActive());
        }

        InterviewPanelMember saved = memberRepository.save(member);
        return mapToMemberResponse(saved);
    }

    public PanelMemberResponse toggleMemberStatus(Long memberId, boolean active) {
        InterviewPanelMember member = memberRepository.findById(memberId)
            .orElseThrow(() -> new IllegalArgumentException("Panel member not found: " + memberId));

        if (active && !member.getPanel().isActive()) {
            throw new IllegalStateException("Cannot activate a member of an inactive panel");
        }

        member.setActive(active);
        return mapToMemberResponse(memberRepository.save(member));
    }

    @Transactional(readOnly = true)
    public List<PanelMemberResponse> getMembersForPanel(Long panelId, boolean activeOnly) {
        if (!panelRepository.existsById(panelId)) {
            throw new IllegalArgumentException("Panel not found: " + panelId);
        }
        List<InterviewPanelMember> members = activeOnly
            ? memberRepository.findByPanelIdAndIsActiveTrueOrderByNameAsc(panelId)
            : memberRepository.findByPanelIdOrderByNameAsc(panelId);
        return members.stream().map(this::mapToMemberResponse).toList();
    }

    // =========================================================================
    // AVAILABILITY SLOT MANAGEMENT & OVERLAP ENFORCEMENT
    // =========================================================================

    public AvailabilitySlotResponse addAvailabilitySlot(Long memberId, CreateAvailabilitySlotRequest request) {
        InterviewPanelMember member = memberRepository.findById(memberId)
            .orElseThrow(() -> new IllegalArgumentException("Panel member not found: " + memberId));

        if (!member.isActive()) {
            throw new IllegalStateException("Cannot add availability for an inactive panel member");
        }
        if (!member.getPanel().isActive()) {
            throw new IllegalStateException("Cannot add availability for a member of an inactive panel");
        }

        validateSlotTimeInterval(request.startTime(), request.endTime());
        validateNoOverlap(memberId, request.startTime(), request.endTime(), null);

        InterviewAvailabilitySlot slot = new InterviewAvailabilitySlot(
            member,
            request.startTime(),
            request.endTime(),
            request.notes()
        );

        InterviewAvailabilitySlot saved = slotRepository.save(slot);
        return mapToSlotResponse(saved);
    }

    public AvailabilitySlotResponse updateAvailabilitySlot(Long slotId, UpdateAvailabilitySlotRequest request) {
        InterviewAvailabilitySlot slot = slotRepository.findById(slotId)
            .orElseThrow(() -> new IllegalArgumentException("Availability slot not found: " + slotId));

        validateSlotTimeInterval(request.startTime(), request.endTime());

        boolean willBeActive = request.isActive() != null ? request.isActive() : slot.isActive();
        if (willBeActive) {
            if (!slot.getPanelMember().isActive()) {
                throw new IllegalStateException("Cannot activate availability for an inactive panel member");
            }
            if (!slot.getPanelMember().getPanel().isActive()) {
                throw new IllegalStateException("Cannot activate availability for a member of an inactive panel");
            }
            validateNoOverlap(slot.getPanelMember().getId(), request.startTime(), request.endTime(), slotId);
        }

        slot.setStartTime(request.startTime());
        slot.setEndTime(request.endTime());
        slot.setNotes(request.notes());
        if (request.isActive() != null) {
            slot.setActive(request.isActive());
        }

        InterviewAvailabilitySlot saved = slotRepository.save(slot);
        return mapToSlotResponse(saved);
    }

    public AvailabilitySlotResponse toggleAvailabilitySlotStatus(Long slotId, boolean active) {
        InterviewAvailabilitySlot slot = slotRepository.findById(slotId)
            .orElseThrow(() -> new IllegalArgumentException("Availability slot not found: " + slotId));

        if (active) {
            if (!slot.getPanelMember().isActive()) {
                throw new IllegalStateException("Cannot activate availability for an inactive panel member");
            }
            if (!slot.getPanelMember().getPanel().isActive()) {
                throw new IllegalStateException("Cannot activate availability for a member of an inactive panel");
            }
            validateNoOverlap(slot.getPanelMember().getId(), slot.getStartTime(), slot.getEndTime(), slotId);
        }

        slot.setActive(active);
        return mapToSlotResponse(slotRepository.save(slot));
    }

    @Transactional(readOnly = true)
    public List<AvailabilitySlotResponse> getSlotsForMember(
        Long memberId,
        boolean activeOnly,
        LocalDateTime startDate,
        LocalDateTime endDate
    ) {
        if (!memberRepository.existsById(memberId)) {
            throw new IllegalArgumentException("Panel member not found: " + memberId);
        }
        return slotRepository.findSlotsWithFilters(memberId, activeOnly, startDate, endDate)
            .stream()
            .map(this::mapToSlotResponse)
            .toList();
    }

    // =========================================================================
    // VALIDATION HELPERS
    // =========================================================================

    private void validateSlotTimeInterval(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Start time and end time are required");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Start time must be strictly before end time");
        }
    }

    /**
     * Enforces the half-open interval overlap rule: [start1, end1) overlaps [start2, end2)
     * if and only if: start1 < end2 && end1 > start2.
     * Adjacent slots (where end1 == start2) do not overlap.
     */
    private void validateNoOverlap(Long memberId, LocalDateTime start, LocalDateTime end, Long excludeSlotId) {
        List<InterviewAvailabilitySlot> overlaps = slotRepository.findOverlappingActiveSlots(
            memberId,
            start,
            end,
            excludeSlotId
        );

        if (!overlaps.isEmpty()) {
            InterviewAvailabilitySlot firstOverlap = overlaps.get(0);
            throw new IllegalArgumentException(
                "Availability slot [" + start + " - " + end + "] overlaps with existing active slot ["
                    + firstOverlap.getStartTime() + " - " + firstOverlap.getEndTime() + "]"
            );
        }
    }

    // =========================================================================
    // RESPONSE MAPPERS
    // =========================================================================

    private RoomResponse mapToRoomResponse(InterviewRoom room) {
        return new RoomResponse(
            room.getId(),
            room.getName(),
            room.getBuilding(),
            room.getLocationDetail(),
            room.getCapacity(),
            room.isActive(),
            room.getNotes(),
            room.getCreatedAt(),
            room.getUpdatedAt()
        );
    }

    private PanelResponse mapToPanelResponse(InterviewPanel panel, boolean includeMembers) {
        List<PanelMemberResponse> memberResponses = includeMembers && panel.getMembers() != null
            ? panel.getMembers().stream().map(this::mapToMemberResponse).toList()
            : List.of();

        return new PanelResponse(
            panel.getId(),
            panel.getDrive() != null ? panel.getDrive().getId() : null,
            panel.getDrive() != null ? panel.getDrive().getTitle() : null,
            panel.getRound() != null ? panel.getRound().getId() : null,
            panel.getRound() != null ? panel.getRound().getName() : null,
            panel.getName(),
            panel.getDescription(),
            panel.isActive(),
            panel.getMembers() != null ? panel.getMembers().size() : 0,
            memberResponses,
            panel.getCreatedAt(),
            panel.getUpdatedAt()
        );
    }

    private PanelMemberResponse mapToMemberResponse(InterviewPanelMember member) {
        return new PanelMemberResponse(
            member.getId(),
            member.getPanel().getId(),
            member.getPanel().getName(),
            member.getUser() != null ? member.getUser().getId() : null,
            member.getName(),
            member.getEmail(),
            member.getPhone(),
            member.getRoleTitle(),
            member.isActive(),
            member.getAvailabilitySlots() != null ? member.getAvailabilitySlots().size() : 0,
            member.getCreatedAt(),
            member.getUpdatedAt()
        );
    }

    private AvailabilitySlotResponse mapToSlotResponse(InterviewAvailabilitySlot slot) {
        return new AvailabilitySlotResponse(
            slot.getId(),
            slot.getPanelMember().getId(),
            slot.getPanelMember().getName(),
            slot.getPanelMember().getPanel().getId(),
            slot.getPanelMember().getPanel().getName(),
            slot.getStartTime(),
            slot.getEndTime(),
            slot.isActive(),
            slot.getNotes(),
            slot.getCreatedAt(),
            slot.getUpdatedAt()
        );
    }
}
