package com.placementdesk.placementdesk_backend.offer.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.offer.dto.OfferHistoryResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponseRequest;
import com.placementdesk.placementdesk_backend.offer.dto.ReviseOfferRequest;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOfferHistory;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferHistoryRepository;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("T46: Offer Response, Revisions, and Expiry Lifecycle Tests")
class OfferResponseWorkflowTest {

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
    private User otherStudent;
    private DriveDraft drive;
    private PlacementOffer offer;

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

        student = new User();
        student.setId(100L);
        student.setEmail("student@college.edu");
        student.setRole(studentRole);

        otherStudent = new User();
        otherStudent.setId(200L);
        otherStudent.setEmail("other@college.edu");
        otherStudent.setRole(studentRole);

        Company company = new Company();
        company.setId(10L);
        company.setName("Apex Global");

        drive = new DriveDraft();
        drive.setId(50L);
        drive.setCompany(company);
        drive.setTitle("Apex Tech Campus Drive");

        offer = new PlacementOffer();
        offer.setId(500L);
        offer.setDrive(drive);
        offer.setStudent(student);
        offer.setRoleDesignation("Associate Software Engineer");
        offer.setCompensationText("CTC: 10 LPA");
        offer.setExpiresAt(LocalDateTime.now().plusDays(5));
        offer.setStatus("ISSUED");
        offer.setVersion(1);
        offer.setIssuedBy(tpo);
        offer.setCreatedAt(LocalDateTime.now().minusDays(1));
        offer.setUpdatedAt(LocalDateTime.now().minusDays(1));
    }

    @Test
    @DisplayName("T46: Candidate successfully accepts current version of valid offer")
    void respondToOffer_Accept_Success() {
        OfferResponseRequest request = new OfferResponseRequest("ACCEPT", 1, "Delighted to accept the offer!");

        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));
        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(inv -> inv.getArgument(0));

        OfferResponse response = offerService.respondToOffer(500L, request, 100L);

        assertEquals("ACCEPTED", response.status());
        assertNotNull(response.responseAt());
        assertEquals("Delighted to accept the offer!", response.responseNotes());

        ArgumentCaptor<PlacementOfferHistory> historyCaptor = ArgumentCaptor.forClass(PlacementOfferHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        assertEquals("ACCEPT", historyCaptor.getValue().getAction());
        assertEquals("ACCEPTED", historyCaptor.getValue().getStatus());
        assertEquals("STUDENT", historyCaptor.getValue().getActorRole());
        assertEquals(student, historyCaptor.getValue().getActor());
    }

    @Test
    @DisplayName("T46: Candidate successfully declines/rejects offer with notes")
    void respondToOffer_Reject_Success() {
        OfferResponseRequest request = new OfferResponseRequest("REJECT", 1, "Decided to pursue higher studies");

        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));
        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(inv -> inv.getArgument(0));

        OfferResponse response = offerService.respondToOffer(500L, request, 100L);

        assertEquals("REJECTED", response.status());
        assertEquals("Decided to pursue higher studies", response.responseNotes());
    }

    @Test
    @DisplayName("T46: Candidate successfully defers offer response")
    void respondToOffer_Defer_Success() {
        OfferResponseRequest request = new OfferResponseRequest("DEFER", 1, "Awaiting another interview outcome");

        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));
        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(inv -> inv.getArgument(0));

        OfferResponse response = offerService.respondToOffer(500L, request, 100L);

        assertEquals("DEFERRED", response.status());
    }

    @Test
    @DisplayName("T46: Rejects acceptance when offer version is stale/superseded")
    void respondToOffer_Rejects_StaleVersionMismatch() {
        offer.setVersion(2); // Offer was revised to v2
        OfferResponseRequest request = new OfferResponseRequest("ACCEPT", 1, "Accepting old terms");

        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.respondToOffer(500L, request, 100L)
        );
        assertTrue(ex.getMessage().contains("Offer version mismatch"));
        verify(offerRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    @DisplayName("T46: Rejects acceptance when offer deadline has expired")
    void respondToOffer_Rejects_ExpiredOffer() {
        offer.setExpiresAt(LocalDateTime.now().minusMinutes(10));
        OfferResponseRequest request = new OfferResponseRequest("ACCEPT", 1, "Accepting late");

        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.respondToOffer(500L, request, 100L)
        );
        assertTrue(ex.getMessage().contains("Offer has expired"));
        assertEquals("EXPIRED", offer.getStatus());
        verify(offerRepository).save(offer);
    }

    @Test
    @DisplayName("T46: Rejects student response when responding to another candidate's offer")
    void respondToOffer_Rejects_CrossStudentUnauthorized() {
        OfferResponseRequest request = new OfferResponseRequest("ACCEPT", 1, null);

        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));

        assertThrows(AccessDeniedException.class, () ->
            offerService.respondToOffer(500L, request, 200L) // other student
        );
        verify(offerRepository, never()).save(any());
    }

    @Test
    @DisplayName("T46: Offer revision increments version, resets response requirement, and notifies only affected student")
    void reviseOffer_IncrementsVersion_ResetsResponse_NotifiesStudent() {
        // Offer was accepted previously
        offer.setStatus("ACCEPTED");
        offer.setResponseAt(LocalDateTime.now().minusDays(1));
        offer.setResponseNotes("Initial acceptance");

        ReviseOfferRequest request = new ReviseOfferRequest(
            "Senior Software Engineer",
            "CTC: 15 LPA (Fixed: 13 LPA, Bonus: 2 LPA)",
            new BigDecimal("1500000.00"),
            new BigDecimal("1300000.00"),
            new BigDecimal("200000.00"),
            "Hyderabad",
            null,
            "Revised terms based on advanced interview performance.",
            "DREAM",
            LocalDateTime.now().plusDays(10),
            "Upgraded role and compensation after final leadership review"
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpo));
        when(offerRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(offer));
        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(inv -> inv.getArgument(0));

        OfferResponse response = offerService.reviseOffer(500L, request, 1L);

        assertEquals(2, response.version());
        assertEquals("ISSUED", response.status()); // reset to ISSUED
        assertNull(response.responseAt()); // response requirement reset
        assertNull(response.responseNotes());
        assertEquals("Senior Software Engineer", response.roleDesignation());
        assertEquals("CTC: 15 LPA (Fixed: 13 LPA, Bonus: 2 LPA)", response.compensationText());

        // Verify history snapshot created for previous version
        ArgumentCaptor<PlacementOfferHistory> historyCaptor = ArgumentCaptor.forClass(PlacementOfferHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        assertEquals(1, historyCaptor.getValue().getVersion());
        assertEquals("REVISED", historyCaptor.getValue().getAction());
        assertEquals("Upgraded role and compensation after final leadership review", historyCaptor.getValue().getNotes());

        // Verify notification sent strictly to the affected student
        ArgumentCaptor<InAppNotification> notifCaptor = ArgumentCaptor.forClass(InAppNotification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        assertEquals(student, notifCaptor.getValue().getRecipient());
        assertTrue(notifCaptor.getValue().getTitle().contains("Version 2"));
    }

    @Test
    @DisplayName("T46: Background scheduled sweep automatically expires elapsed offers")
    void expirePendingOffers_Sweep_TransitionsExpiredOffers() {
        PlacementOffer expired1 = new PlacementOffer();
        expired1.setId(601L);
        expired1.setStatus("ISSUED");
        expired1.setVersion(1);
        expired1.setRoleDesignation("Engineer");
        expired1.setCompensationText("8 LPA");
        expired1.setExpiresAt(LocalDateTime.now().minusHours(2));
        expired1.setIssuedBy(tpo);

        when(offerRepository.findByStatusAndExpiresAtBefore(eq("ISSUED"), any(LocalDateTime.class)))
            .thenReturn(List.of(expired1));

        offerService.expirePendingOffers();

        assertEquals("EXPIRED", expired1.getStatus());
        verify(offerRepository).save(expired1);

        ArgumentCaptor<PlacementOfferHistory> historyCaptor = ArgumentCaptor.forClass(PlacementOfferHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        assertEquals("EXPIRED", historyCaptor.getValue().getAction());
        assertEquals("SYSTEM", historyCaptor.getValue().getActorRole());
    }

    @Test
    @DisplayName("T46: Offer history returns audit timeline")
    void getOfferHistory_ReturnsChronologicalHistory() {
        PlacementOfferHistory h1 = new PlacementOfferHistory(offer, 1, "Role", "10 LPA", null, LocalDateTime.now(), "ISSUED", "ISSUED", tpo, "TPO", "Initial");
        h1.setId(10L);

        when(offerRepository.existsById(500L)).thenReturn(true);
        when(historyRepository.findByOffer_IdOrderByVersionDesc(500L)).thenReturn(List.of(h1));

        List<OfferHistoryResponse> history = offerService.getOfferHistory(500L);
        assertEquals(1, history.size());
        assertEquals(1, history.get(0).version());
        assertEquals("ISSUED", history.get(0).action());
    }
}
