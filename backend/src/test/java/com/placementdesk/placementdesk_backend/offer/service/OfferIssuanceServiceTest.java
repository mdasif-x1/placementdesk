package com.placementdesk.placementdesk_backend.offer.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.offer.dto.IssueOfferRequest;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.SelectedCandidateResponse;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOfferHistory;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferHistoryRepository;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("T45: Offer Issuance Rules & Qualification Verification Tests")
class OfferIssuanceServiceTest {

    @Mock
    private PlacementOfferRepository offerRepository;

    @Mock
    private PlacementOfferHistoryRepository historyRepository;

    @Mock
    private DriveDraftRepository driveRepository;

    @Mock
    private DriveRoundRepository roundRepository;

    @Mock
    private DriveRoundResultRepository resultRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentProfileRepository profileRepository;

    @Mock
    private InAppNotificationRepository notificationRepository;

    @InjectMocks
    private OfferService offerService;

    private User tpo;
    private User student;
    private DriveDraft drive;
    private Company company;
    private DriveRound round1;
    private DriveRound round2;
    private DriveRoundResult qualifiedResult;

    @BeforeEach
    void setUp() {
        Role tpoRole = new Role();
        tpoRole.setName("ROLE_TPO");

        Role studentRole = new Role();
        studentRole.setName("ROLE_STUDENT");

        tpo = new User();
        tpo.setId(1L);
        tpo.setEmail("tpo@college.edu");
        tpo.setRole(tpoRole);
        tpo.setAccountState("APPROVED");

        student = new User();
        student.setId(100L);
        student.setEmail("candidate@college.edu");
        student.setRole(studentRole);
        student.setAccountState("APPROVED");

        company = new Company();
        company.setId(10L);
        company.setName("Acme Tech Solutions");

        drive = new DriveDraft();
        drive.setId(50L);
        drive.setCompany(company);
        drive.setTitle("Acme Campus Drive 2026");
        drive.setRole("Software Engineer");
        drive.setPackageLpa(new BigDecimal("12.00"));

        round1 = new DriveRound(drive, 1, "Online Assessment", "ONLINE_TEST", "OA", "ALL_REGISTERED");
        round1.setId(501L);

        round2 = new DriveRound(drive, 2, "Technical Interview & HR", "INTERVIEW", "Final Round", "QUALIFIED_PREVIOUS_ROUND");
        round2.setId(502L);

        qualifiedResult = new DriveRoundResult();
        qualifiedResult.setId(800L);
        qualifiedResult.setRound(round2);
        qualifiedResult.setStudent(student);
        qualifiedResult.setStatus("QUALIFIED");
        qualifiedResult.setScore("88");
    }

    @Test
    @DisplayName("T45: Successfully issues offer to final round qualified candidate")
    void issueOffer_Successful_FinalQualifiedCandidate() {
        IssueOfferRequest request = new IssueOfferRequest(
            50L,
            100L,
            "Software Engineer",
            "CTC: 12 LPA (Fixed: 10 LPA, Bonus: 2 LPA)",
            new BigDecimal("1200000.00"),
            new BigDecimal("1000000.00"),
            new BigDecimal("200000.00"),
            "Bengaluru",
            LocalDate.now().plusMonths(6),
            "Welcome to Acme Tech Solutions. We are pleased to offer you the role of Software Engineer.",
            "REGULAR",
            LocalDateTime.now().plusDays(7),
            "Initial offer issuance"
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(userRepository.findById(100L)).thenReturn(Optional.of(student));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(50L)).thenReturn(List.of(round1, round2));
        when(resultRepository.findByRound_IdAndStudent_Id(502L, 100L)).thenReturn(Optional.of(qualifiedResult));
        when(offerRepository.findByDrive_IdAndStudent_Id(50L, 100L)).thenReturn(Optional.empty());

        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(inv -> {
            PlacementOffer saved = inv.getArgument(0);
            saved.setId(1000L);
            saved.setCreatedAt(LocalDateTime.now());
            saved.setUpdatedAt(LocalDateTime.now());
            return saved;
        });

        OfferResponse response = offerService.issueOffer(request, 1L);

        assertNotNull(response);
        assertEquals(1000L, response.id());
        assertEquals("ISSUED", response.status());
        assertEquals(1, response.version());
        assertEquals("Software Engineer", response.roleDesignation());
        assertEquals("CTC: 12 LPA (Fixed: 10 LPA, Bonus: 2 LPA)", response.compensationText());
        assertFalse(response.isExpired());

        // Verify history snapshot
        ArgumentCaptor<PlacementOfferHistory> historyCaptor = ArgumentCaptor.forClass(PlacementOfferHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        assertEquals("ISSUED", historyCaptor.getValue().getAction());
        assertEquals(1, historyCaptor.getValue().getVersion());
        assertEquals("TPO", historyCaptor.getValue().getActorRole());

        // Verify notification enqueued for student
        ArgumentCaptor<InAppNotification> notifCaptor = ArgumentCaptor.forClass(InAppNotification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        assertEquals(student, notifCaptor.getValue().getRecipient());
        assertEquals("OFFER", notifCaptor.getValue().getNotificationType());
    }

    @Test
    @DisplayName("T45: Rejects offer issuance when student is NOT qualified in final round")
    void issueOffer_Rejects_StudentNotQualifiedInFinalRound() {
        qualifiedResult.setStatus("REJECTED");

        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().plusDays(7), null
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(userRepository.findById(100L)).thenReturn(Optional.of(student));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(50L)).thenReturn(List.of(round1, round2));
        when(resultRepository.findByRound_IdAndStudent_Id(502L, 100L)).thenReturn(Optional.of(qualifiedResult));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.issueOffer(request, 1L)
        );
        assertTrue(ex.getMessage().contains("Cannot issue offer: Student is not QUALIFIED in final round"));
        verify(offerRepository, never()).save(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("T45: Rejects offer issuance when student has no result in final round")
    void issueOffer_Rejects_StudentHasNoResultInFinalRound() {
        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().plusDays(7), null
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(userRepository.findById(100L)).thenReturn(Optional.of(student));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(50L)).thenReturn(List.of(round1, round2));
        when(resultRepository.findByRound_IdAndStudent_Id(502L, 100L)).thenReturn(Optional.empty());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.issueOffer(request, 1L)
        );
        assertTrue(ex.getMessage().contains("Student has no evaluation result recorded in final round"));
        verify(offerRepository, never()).save(any());
    }

    @Test
    @DisplayName("T45: Rejects offer issuance if candidate is not APPROVED")
    void issueOffer_Rejects_UnapprovedStudent() {
        student.setAccountState("SUSPENDED");

        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().plusDays(7), null
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(userRepository.findById(100L)).thenReturn(Optional.of(student));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.issueOffer(request, 1L)
        );
        assertTrue(ex.getMessage().contains("Student account is not APPROVED"));
        verify(offerRepository, never()).save(any());
    }

    @Test
    @DisplayName("T45: Enforces duplicate active offer rule within same drive")
    void issueOffer_Rejects_DuplicateActiveOffer() {
        PlacementOffer existingOffer = new PlacementOffer();
        existingOffer.setId(999L);
        existingOffer.setStatus("ISSUED");
        existingOffer.setVersion(1);

        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().plusDays(7), null
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(userRepository.findById(100L)).thenReturn(Optional.of(student));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(50L)).thenReturn(List.of(round1, round2));
        when(resultRepository.findByRound_IdAndStudent_Id(502L, 100L)).thenReturn(Optional.of(qualifiedResult));
        when(offerRepository.findByDrive_IdAndStudent_Id(50L, 100L)).thenReturn(Optional.of(existingOffer));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.issueOffer(request, 1L)
        );
        assertTrue(ex.getMessage().contains("An active offer already exists for candidate in this drive"));
        verify(offerRepository, never()).save(any());
    }

    @Test
    @DisplayName("T45: Rejects offer with past expiry date")
    void issueOffer_Rejects_PastExpiry() {
        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().minusDays(1), null
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(userRepository.findById(100L)).thenReturn(Optional.of(student));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(50L)).thenReturn(List.of(round1, round2));
        when(resultRepository.findByRound_IdAndStudent_Id(502L, 100L)).thenReturn(Optional.of(qualifiedResult));
        when(offerRepository.findByDrive_IdAndStudent_Id(50L, 100L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            offerService.issueOffer(request, 1L)
        );
        assertTrue(ex.getMessage().contains("Offer expiry date must be strictly in the future"));
    }

    @Test
    @DisplayName("T45: Selected candidates list returns qualified students with offer status")
    void getSelectedCandidates_ReturnsFinalQualifiedCandidatesWithOfferStatus() {
        StudentProfile profile = new StudentProfile();
        profile.setUser(student);
        profile.setFullName("John Doe");
        profile.setRollNumber("CS2026-001");

        when(driveRepository.findById(50L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(50L)).thenReturn(List.of(round1, round2));
        when(resultRepository.findByRound_IdAndStatus(502L, "QUALIFIED")).thenReturn(List.of(qualifiedResult));
        when(profileRepository.findByUser_IdIn(Set.of(100L))).thenReturn(List.of(profile));
        when(offerRepository.findByDrive_IdAndStudent_Id(50L, 100L)).thenReturn(Optional.empty());

        List<SelectedCandidateResponse> list = offerService.getSelectedCandidates(50L);

        assertEquals(1, list.size());
        assertEquals("John Doe", list.get(0).fullName());
        assertEquals("CS2026-001", list.get(0).rollNumber());
        assertEquals(502L, list.get(0).finalRoundId());
        assertEquals("QUALIFIED", list.get(0).qualificationStatus());
        assertFalse(list.get(0).hasActiveOffer());
    }
}
