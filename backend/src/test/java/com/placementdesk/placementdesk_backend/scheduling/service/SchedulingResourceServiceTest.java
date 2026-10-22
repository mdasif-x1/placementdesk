package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchedulingResourceServiceTest {

    @Autowired
    private SchedulingResourceService schedulingService;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DriveDraftRepository driveDraftRepository;

    @Autowired
    private DriveRoundRepository driveRoundRepository;

    private DriveDraft testDrive;
    private DriveRound testRound;

    @BeforeEach
    void setUp() {
        Company company = new Company();
        company.setName("Test Corp");
        company = companyRepository.save(company);
        testDrive = new DriveDraft();
        testDrive.setCompany(company);
        testDrive.setTitle("Software Engineer Drive 2026");
        testDrive.setStatus("PUBLISHED");
        testDrive = driveDraftRepository.save(testDrive);

        testRound = new DriveRound(
            testDrive,
            1,
            "Technical Interview 1",
            "TECHNICAL_INTERVIEW",
            "First round technical evaluation",
            "QUALIFIED_PREVIOUS_ROUND"
        );
        testRound = driveRoundRepository.save(testRound);
    }

    // =========================================================================
    // ROOM TESTS
    // =========================================================================

    @Test
    @DisplayName("Create room successfully with valid inputs")
    void testCreateRoomSuccess() {
        CreateRoomRequest request = new CreateRoomRequest(
            "Seminar Hall A",
            "Engineering Block 2",
            "Room 204, Second Floor",
            4,
            "Equipped with 4 interview desks"
        );

        RoomResponse response = schedulingService.createRoom(request);

        assertThat(response.id()).isNotNull();
        assertThat(response.name()).isEqualTo("Seminar Hall A");
        assertThat(response.building()).isEqualTo("Engineering Block 2");
        assertThat(response.capacity()).isEqualTo(4);
        assertThat(response.isActive()).isTrue();
    }

    @Test
    @DisplayName("Reject room creation with duplicate name")
    void testCreateRoomDuplicateName() {
        schedulingService.createRoom(new CreateRoomRequest("Lab 1", "Main Block", null, 2, null));

        assertThatThrownBy(() ->
            schedulingService.createRoom(new CreateRoomRequest("lab 1", "Other Block", null, 3, null))
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Reject room creation with invalid capacity < 1")
    void testCreateRoomInvalidCapacity() {
        assertThatThrownBy(() ->
            schedulingService.createRoom(new CreateRoomRequest("Small Booth", "Block A", null, 0, null))
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("capacity must be at least 1");
    }

    @Test
    @DisplayName("Update room and toggle active status")
    void testUpdateRoomAndToggleStatus() {
        RoomResponse created = schedulingService.createRoom(
            new CreateRoomRequest("Interview Pod 1", "Library", null, 1, null)
        );

        RoomResponse updated = schedulingService.updateRoom(
            created.id(),
            new UpdateRoomRequest("Interview Pod 1A", "Library Wing B", "Corner Pod", 2, true, "Updated notes")
        );
        assertThat(updated.name()).isEqualTo("Interview Pod 1A");
        assertThat(updated.capacity()).isEqualTo(2);

        RoomResponse deactivated = schedulingService.toggleRoomStatus(created.id(), false);
        assertThat(deactivated.isActive()).isFalse();

        List<RoomResponse> activeRooms = schedulingService.getAllRooms(true);
        assertThat(activeRooms).noneMatch(r -> r.id().equals(created.id()));

        List<RoomResponse> allRooms = schedulingService.getAllRooms(false);
        assertThat(allRooms).anyMatch(r -> r.id().equals(created.id()));
    }

    // =========================================================================
    // PANEL & MEMBER TESTS
    // =========================================================================

    @Test
    @DisplayName("Create panel with drive and round links")
    void testCreatePanelSuccess() {
        CreatePanelRequest request = new CreatePanelRequest(
            testDrive.getId(),
            testRound.getId(),
            "Backend Systems Panel",
            "Focus on Java, DB, and Concurrency"
        );

        PanelResponse response = schedulingService.createPanel(request);

        assertThat(response.id()).isNotNull();
        assertThat(response.name()).isEqualTo("Backend Systems Panel");
        assertThat(response.driveId()).isEqualTo(testDrive.getId());
        assertThat(response.roundId()).isEqualTo(testRound.getId());
        assertThat(response.isActive()).isTrue();
        assertThat(response.memberCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Assign interviewer to panel and reject duplicate email on same panel")
    void testAssignInterviewerAndRejectDuplicate() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(testDrive.getId(), testRound.getId(), "Frontend Panel", null)
        );

        AddPanelMemberRequest memberRequest = new AddPanelMemberRequest(
            null,
            "Jane Doe",
            "jane.doe@techcorp.com",
            "+919876543210",
            "Staff Engineer"
        );

        PanelMemberResponse member = schedulingService.addMemberToPanel(panel.id(), memberRequest);
        assertThat(member.id()).isNotNull();
        assertThat(member.panelId()).isEqualTo(panel.id());
        assertThat(member.email()).isEqualTo("jane.doe@techcorp.com");
        assertThat(member.isActive()).isTrue();

        // Duplicate email on same panel must fail
        assertThatThrownBy(() ->
            schedulingService.addMemberToPanel(panel.id(), memberRequest)
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("already assigned to this panel");
    }

    @Test
    @DisplayName("Reject assigning member to an inactive panel")
    void testRejectMemberAssignmentToInactivePanel() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "Deprecated Panel", null)
        );
        schedulingService.togglePanelStatus(panel.id(), false);

        AddPanelMemberRequest memberRequest = new AddPanelMemberRequest(
            null,
            "John Smith",
            "john.smith@techcorp.com",
            null,
            null
        );

        assertThatThrownBy(() ->
            schedulingService.addMemberToPanel(panel.id(), memberRequest)
        )
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("inactive panel");
    }

    // =========================================================================
    // AVAILABILITY & OVERLAP TESTS
    // =========================================================================

    @Test
    @DisplayName("Create valid availability slot")
    void testCreateAvailabilitySlotSuccess() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(testDrive.getId(), testRound.getId(), "Cloud Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Alice Engineer", "alice@cloud.com", null, "Lead")
        );

        LocalDateTime start = LocalDateTime.of(2026, 10, 25, 9, 0);
        LocalDateTime end = LocalDateTime.of(2026, 10, 25, 11, 0);

        AvailabilitySlotResponse slot = schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(start, end, "Morning interview block")
        );

        assertThat(slot.id()).isNotNull();
        assertThat(slot.panelMemberId()).isEqualTo(member.id());
        assertThat(slot.startTime()).isEqualTo(start);
        assertThat(slot.endTime()).isEqualTo(end);
        assertThat(slot.isActive()).isTrue();
    }

    @Test
    @DisplayName("Reject availability slot when end_time is not after start_time")
    void testRejectInvalidInterval() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "AI Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Bob Researcher", "bob@ai.com", null, null)
        );

        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0);

        // Equal start and end
        assertThatThrownBy(() ->
            schedulingService.addAvailabilitySlot(
                member.id(),
                new CreateAvailabilitySlotRequest(time, time, null)
            )
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Start time must be strictly before end time");

        // End before start
        assertThatThrownBy(() ->
            schedulingService.addAvailabilitySlot(
                member.id(),
                new CreateAvailabilitySlotRequest(time.plusHours(1), time, null)
            )
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Start time must be strictly before end time");
    }

    @Test
    @DisplayName("Enforce interval overlap rejection for same member")
    void testRejectOverlappingAvailabilityForSameMember() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "DevOps Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Charlie Infra", "charlie@infra.com", null, null)
        );

        // Slot 1: 09:00 to 11:00
        schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 9, 0),
                LocalDateTime.of(2026, 10, 25, 11, 0),
                "Slot 1"
            )
        );

        // Overlapping candidate: 10:00 to 12:00 (overlaps 10:00 - 11:00)
        assertThatThrownBy(() ->
            schedulingService.addAvailabilitySlot(
                member.id(),
                new CreateAvailabilitySlotRequest(
                    LocalDateTime.of(2026, 10, 25, 10, 0),
                    LocalDateTime.of(2026, 10, 25, 12, 0),
                    "Slot 2 Overlap"
                )
            )
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("overlaps with existing active slot");

        // Enclosed candidate: 09:30 to 10:30 (fully inside Slot 1)
        assertThatThrownBy(() ->
            schedulingService.addAvailabilitySlot(
                member.id(),
                new CreateAvailabilitySlotRequest(
                    LocalDateTime.of(2026, 10, 25, 9, 30),
                    LocalDateTime.of(2026, 10, 25, 10, 30),
                    "Slot 3 Enclosed"
                )
            )
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("overlaps with existing active slot");
    }

    @Test
    @DisplayName("Allow adjacent non-overlapping availability slots")
    void testAllowAdjacentAvailabilitySlots() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "Mobile Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Dana Mobile", "dana@mobile.com", null, null)
        );

        // Slot 1: 09:00 to 11:00
        AvailabilitySlotResponse slot1 = schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 9, 0),
                LocalDateTime.of(2026, 10, 25, 11, 0),
                "Morning Block 1"
            )
        );

        // Slot 2: 11:00 to 13:00 (exact adjacent boundary)
        AvailabilitySlotResponse slot2 = schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 11, 0),
                LocalDateTime.of(2026, 10, 25, 13, 0),
                "Morning Block 2"
            )
        );

        assertThat(slot1.id()).isNotNull();
        assertThat(slot2.id()).isNotNull();
        assertThat(slot1.endTime()).isEqualTo(slot2.startTime());
    }

    @Test
    @DisplayName("Update availability slot without falsely detecting overlap with itself")
    void testUpdateSlotWithoutSelfOverlap() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "Security Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Eve Security", "eve@sec.com", null, null)
        );

        AvailabilitySlotResponse slot = schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 14, 0),
                LocalDateTime.of(2026, 10, 25, 16, 0),
                "Original Afternoon"
            )
        );

        // Shift by 30 mins: 14:30 to 16:30 (overlaps old time of same slot, but should succeed!)
        AvailabilitySlotResponse updated = schedulingService.updateAvailabilitySlot(
            slot.id(),
            new UpdateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 14, 30),
                LocalDateTime.of(2026, 10, 25, 16, 30),
                true,
                "Shifted Afternoon"
            )
        );

        assertThat(updated.startTime()).isEqualTo(LocalDateTime.of(2026, 10, 25, 14, 30));
        assertThat(updated.endTime()).isEqualTo(LocalDateTime.of(2026, 10, 25, 16, 30));
    }

    @Test
    @DisplayName("Reject reactivation of inactive slot when it would overlap an active slot")
    void testRejectReactivationWithOverlap() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "QA Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Frank QA", "frank@qa.com", null, null)
        );

        // Slot 1: 10:00 to 12:00, then deactivated
        AvailabilitySlotResponse slot1 = schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 10, 0),
                LocalDateTime.of(2026, 10, 25, 12, 0),
                "Slot 1"
            )
        );
        schedulingService.toggleAvailabilitySlotStatus(slot1.id(), false);

        // Slot 2: 11:00 to 13:00 (active, takes place during former slot1 time)
        schedulingService.addAvailabilitySlot(
            member.id(),
            new CreateAvailabilitySlotRequest(
                LocalDateTime.of(2026, 10, 25, 11, 0),
                LocalDateTime.of(2026, 10, 25, 13, 0),
                "Slot 2 Active"
            )
        );

        // Attempting to reactivate Slot 1 must fail due to overlap with Slot 2!
        assertThatThrownBy(() ->
            schedulingService.toggleAvailabilitySlotStatus(slot1.id(), true)
        )
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("overlaps with existing active slot");
    }

    @Test
    @DisplayName("Reject adding availability for inactive panel member")
    void testRejectAvailabilityForInactiveMember() {
        PanelResponse panel = schedulingService.createPanel(
            new CreatePanelRequest(null, null, "Arch Panel", null)
        );
        PanelMemberResponse member = schedulingService.addMemberToPanel(
            panel.id(),
            new AddPanelMemberRequest(null, "Grace Arch", "grace@arch.com", null, null)
        );
        schedulingService.toggleMemberStatus(member.id(), false);

        assertThatThrownBy(() ->
            schedulingService.addAvailabilitySlot(
                member.id(),
                new CreateAvailabilitySlotRequest(
                    LocalDateTime.of(2026, 10, 25, 9, 0),
                    LocalDateTime.of(2026, 10, 25, 10, 0),
                    null
                )
            )
        )
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("inactive panel member");
    }
}
