package com.placementdesk.placementdesk_backend.scheduling.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class StudentScheduleExperienceTest {

    @Mock
    private InterviewAllocationRepository allocationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SchedulingAllocationService allocationService;

    private CalendarIcsService calendarIcsService;

    private User student1;
    private User student2;
    private DriveDraft drive;
    private DriveRound round;
    private DriveApplication application;
    private InterviewRoom room;
    private InterviewPanel panel;
    private InterviewPanelMember member;
    private InterviewAllocation publishedAlloc;
    private InterviewAllocation draftAlloc;

    @BeforeEach
    void setUp() {
        calendarIcsService = new CalendarIcsService();

        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        student1 = new User();
        student1.setId(101L);
        student1.setEmail("student1@kit.ac.in");
        student1.setRole(studentRole);

        student2 = new User();
        student2.setId(102L);
        student2.setEmail("student2@kit.ac.in");
        student2.setRole(studentRole);

        Company company = new Company();
        company.setName("Acme Corp");

        drive = new DriveDraft();
        drive.setId(1L);
        drive.setTitle("Acme Tech Drive 2026");
        drive.setCompany(company);

        round = new DriveRound();
        round.setId(10L);
        round.setDrive(drive);
        round.setRoundSequence(1);
        round.setName("Technical Interview");

        application = new DriveApplication();
        application.setId(201L);
        application.setStudent(student1);
        application.setDrive(drive);

        room = new InterviewRoom();
        room.setId(5L);
        room.setName("Hall Alpha");
        room.setBuilding("Block D");
        room.setCapacity(2);
        room.setActive(true);

        panel = new InterviewPanel();
        panel.setId(3L);
        panel.setName("Technical Panel 1");
        panel.setActive(true);

        member = new InterviewPanelMember();
        member.setId(7L);
        member.setPanel(panel);
        member.setName("Dr. Ada Lovelace");
        member.setEmail("ada@tech.org");
        member.setRoleTitle("Lead Architect");
        member.setActive(true);

        publishedAlloc = new InterviewAllocation(
            drive, round, application, student1, panel, member, room,
            LocalDateTime.of(2026, 11, 15, 10, 0),
            LocalDateTime.of(2026, 11, 15, 11, 0),
            "Carry student identity card",
            null
        );
        publishedAlloc.setId(501L);
        publishedAlloc.setPublished(true);
        publishedAlloc.setScheduleVersion(1);

        draftAlloc = new InterviewAllocation(
            drive, round, application, student1, panel, member, room,
            LocalDateTime.of(2026, 11, 16, 10, 0),
            LocalDateTime.of(2026, 11, 16, 11, 0),
            "Draft note",
            null
        );
        draftAlloc.setId(502L);
        draftAlloc.setPublished(false);
    }

    @Test
    @DisplayName("T41: CalendarIcsService generates compliant RFC 5545 iCalendar content with valid UTC conversion")
    void testCalendarIcsGeneration() {
        String ics = calendarIcsService.generateIcsForAllocation(publishedAlloc);

        assertThat(ics).isNotNull();
        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n");
        assertThat(ics).endsWith("END:VCALENDAR\r\n");
        assertThat(ics).contains("VERSION:2.0");
        assertThat(ics).contains("PRODID:-//PlacementDesk//Campus Placement Scheduling//EN");
        assertThat(ics).contains("BEGIN:VEVENT");
        assertThat(ics).contains("UID:interview-allocation-501@placementdesk");
        // 2026-11-15 10:00 IST -> 04:30 UTC
        assertThat(ics).contains("DTSTART:20261115T043000Z");
        assertThat(ics).contains("DTEND:20261115T053000Z");
        assertThat(ics).contains("SUMMARY:Interview: Acme Corp - Round 1 (Technical Interview)");
        assertThat(ics).contains("LOCATION:Hall Alpha\\, Block D");
        assertThat(ics).contains("STATUS:CONFIRMED");
        assertThat(ics).contains("Carry student identity card");
        assertThat(ics).contains("END:VEVENT");
    }

    @Test
    @DisplayName("T41: Cancelled interview reflection in .ics calendar feed")
    void testCalendarIcsCancelledEvent() {
        publishedAlloc.setStatus("CANCELLED");
        publishedAlloc.setCancellationReason("Candidate withdrew");

        String ics = calendarIcsService.generateIcsForAllocation(publishedAlloc);

        assertThat(ics).contains("STATUS:CANCELLED");
        assertThat(ics).contains("Reason: Candidate withdrew");
    }

    @Test
    @DisplayName("T41: Multi-event .ics generation for student bulk calendar export")
    void testMultiEventIcsGeneration() {
        InterviewAllocation alloc2 = new InterviewAllocation(
            drive, round, application, student1, panel, member, room,
            LocalDateTime.of(2026, 11, 18, 14, 0),
            LocalDateTime.of(2026, 11, 18, 15, 0),
            "Second round",
            null
        );
        alloc2.setId(503L);
        alloc2.setPublished(true);

        String ics = calendarIcsService.generateIcsForAllocations(List.of(publishedAlloc, alloc2));

        assertThat(ics).contains("UID:interview-allocation-501@placementdesk");
        assertThat(ics).contains("UID:interview-allocation-503@placementdesk");
        int count = ics.split("BEGIN:VEVENT").length - 1;
        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("T41: Privacy Invariant — Unauthorized student cannot access another student's allocation for .ics download")
    void testCrossStudentCalendarAccessDenied() {
        when(userRepository.findByEmail("student2@kit.ac.in")).thenReturn(Optional.of(student2));
        when(allocationRepository.findById(501L)).thenReturn(Optional.of(publishedAlloc));

        assertThatThrownBy(() -> allocationService.getPublishedAllocationForStudent(501L, "student2@kit.ac.in"))
            .isInstanceOf(AccessDeniedException.class)
            .hasMessageContaining("Unauthorized to access this interview allocation");
    }

    @Test
    @DisplayName("T41: Privacy Invariant — Unpublished draft allocation cannot be accessed for .ics download")
    void testUnpublishedAllocationCannotBeExported() {
        when(userRepository.findByEmail("student1@kit.ac.in")).thenReturn(Optional.of(student1));
        when(allocationRepository.findById(502L)).thenReturn(Optional.of(draftAlloc));

        assertThatThrownBy(() -> allocationService.getPublishedAllocationForStudent(502L, "student1@kit.ac.in"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Allocation is not yet published");
    }

    @Test
    @DisplayName("T41: Student can successfully retrieve own published allocation for .ics calendar download")
    void testStudentCanAccessOwnPublishedAllocation() {
        when(userRepository.findByEmail("student1@kit.ac.in")).thenReturn(Optional.of(student1));
        when(allocationRepository.findById(501L)).thenReturn(Optional.of(publishedAlloc));

        InterviewAllocation result = allocationService.getPublishedAllocationForStudent(501L, "student1@kit.ac.in");

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(501L);
        assertThat(result.isPublished()).isTrue();
    }
}
