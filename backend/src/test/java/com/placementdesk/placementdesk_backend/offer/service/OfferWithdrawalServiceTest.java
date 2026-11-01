package com.placementdesk.placementdesk_backend.offer.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponseRequest;
import com.placementdesk.placementdesk_backend.offer.dto.WithdrawOfferRequest;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOfferHistory;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferHistoryRepository;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
@DisplayName("T47: Offer Withdrawal and Audit History Tests")
class OfferWithdrawalServiceTest {

    @Mock
    private PlacementOfferRepository offerRepository;

    @Mock
    private PlacementOfferHistoryRepository historyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    @Mock
    private InAppNotificationRepository notificationRepository;

    @InjectMocks
    private OfferService offerService;

    private User tpoUser;
    private User studentUser;
    private DriveDraft drive;
    private PlacementOffer activeOffer;

    @BeforeEach
    void setUp() {
        Role tpoRole = new Role();
        tpoRole.setName("ROLE_TPO");
        tpoUser = new User();
        tpoUser.setId(1L);
        tpoUser.setEmail("tpo@college.edu");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");

        Role studentRole = new Role();
        studentRole.setName("ROLE_STUDENT");
        studentUser = new User();
        studentUser.setId(100L);
        studentUser.setEmail("student@college.edu");
        studentUser.setRole(studentRole);
        studentUser.setAccountState("APPROVED");

        Company company = new Company();
        company.setId(10L);
        company.setName("Acme Corp");

        drive = new DriveDraft();
        drive.setId(50L);
        drive.setTitle("Software Engineer Campus Drive");
        drive.setCompany(company);
        drive.setStatus("PUBLISHED");

        activeOffer = new PlacementOffer();
        activeOffer.setId(1L);
        activeOffer.setDrive(drive);
        activeOffer.setStudent(studentUser);
        activeOffer.setIssuedBy(tpoUser);
        activeOffer.setRoleDesignation("Software Engineer");
        activeOffer.setCompensationText("12 LPA");
        activeOffer.setCtcAmount(new BigDecimal("1200000.00"));
        activeOffer.setOfferCategory("REGULAR");
        activeOffer.setStatus("ISSUED");
        activeOffer.setVersion(1);
        activeOffer.setExpiresAt(LocalDateTime.now().plusDays(7));
        activeOffer.setCreatedAt(LocalDateTime.now().minusDays(1));
        activeOffer.setUpdatedAt(LocalDateTime.now().minusDays(1));
    }

    @Test
    @DisplayName("T47: Valid withdrawal of ISSUED offer updates state, records history, and notifies student")
    void withdrawOffer_Success_IssuedOffer() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));
        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Role requirement cancelled by employer", false);

        OfferResponse response = offerService.withdrawOffer(1L, request, 1L);

        assertNotNull(response);
        assertEquals("WITHDRAWN", response.status());
        assertEquals("Role requirement cancelled by employer", response.withdrawalReason());
        assertNotNull(response.withdrawnAt());

        // Verify offer state
        assertEquals("WITHDRAWN", activeOffer.getStatus());
        assertEquals("Role requirement cancelled by employer", activeOffer.getWithdrawalReason());
        assertNotNull(activeOffer.getWithdrawnAt());

        // Verify history snapshot
        ArgumentCaptor<PlacementOfferHistory> historyCaptor = ArgumentCaptor.forClass(PlacementOfferHistory.class);
        verify(historyRepository).save(historyCaptor.capture());
        PlacementOfferHistory savedHistory = historyCaptor.getValue();
        assertEquals("WITHDRAWN", savedHistory.getAction());
        assertEquals(activeOffer.getVersion(), savedHistory.getVersion());
        assertEquals("Role requirement cancelled by employer", savedHistory.getNotes());
        assertEquals(tpoUser, savedHistory.getActor());

        // Verify notification
        verify(notificationRepository).save(any(InAppNotification.class));
    }

    @Test
    @DisplayName("T47: Valid withdrawal of ACCEPTED offer succeeds when explicit confirmation is true")
    void withdrawOffer_Success_AcceptedOffer_WithConfirmation() {
        activeOffer.setStatus("ACCEPTED");
        activeOffer.setResponseAt(LocalDateTime.now().minusDays(1));

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));
        when(offerRepository.save(any(PlacementOffer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Company rescinded hiring quota", true);

        OfferResponse response = offerService.withdrawOffer(1L, request, 1L);

        assertEquals("WITHDRAWN", response.status());
        assertEquals("WITHDRAWN", activeOffer.getStatus());
        verify(historyRepository).save(any(PlacementOfferHistory.class));
    }

    @Test
    @DisplayName("T47: Withdrawal of ACCEPTED offer throws IllegalStateException if confirmation is missing")
    void withdrawOffer_Throws_AcceptedOffer_WithoutConfirmation() {
        activeOffer.setStatus("ACCEPTED");

        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Company rescinded hiring quota", false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.withdrawOffer(1L, request, 1L)
        );
        assertTrue(ex.getMessage().contains("explicit confirmation"));
        verify(offerRepository, never()).save(any());
    }

    @Test
    @DisplayName("T47: Blank withdrawal reason throws IllegalArgumentException")
    void withdrawOffer_Throws_BlankReason() {
        WithdrawOfferRequest requestBlank = new WithdrawOfferRequest("   ", false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            offerService.withdrawOffer(1L, requestBlank, 1L)
        );
        assertTrue(ex.getMessage().contains("mandatory"));
    }

    @Test
    @DisplayName("T47: Withdrawal of already WITHDRAWN offer throws IllegalStateException")
    void withdrawOffer_Throws_AlreadyWithdrawn() {
        activeOffer.setStatus("WITHDRAWN");
        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Another reason", false);

        assertThrows(IllegalStateException.class, () ->
            offerService.withdrawOffer(1L, request, 1L)
        );
    }

    @Test
    @DisplayName("T47: Withdrawal of EXPIRED offer throws IllegalStateException")
    void withdrawOffer_Throws_ExpiredOffer() {
        activeOffer.setStatus("EXPIRED");
        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Reason", false);

        assertThrows(IllegalStateException.class, () ->
            offerService.withdrawOffer(1L, request, 1L)
        );
    }

    @Test
    @DisplayName("T47: Withdrawal of REJECTED offer throws IllegalStateException")
    void withdrawOffer_Throws_RejectedOffer() {
        activeOffer.setStatus("REJECTED");
        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Reason", false);

        assertThrows(IllegalStateException.class, () ->
            offerService.withdrawOffer(1L, request, 1L)
        );
    }

    @Test
    @DisplayName("T47: Withdrawal throws IllegalStateException when drive is COMPLETED")
    void withdrawOffer_Throws_DriveCompleted() {
        drive.setStatus("COMPLETED");
        when(userRepository.findById(1L)).thenReturn(Optional.of(tpoUser));
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));

        WithdrawOfferRequest request = new WithdrawOfferRequest("Reason", false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.withdrawOffer(1L, request, 1L)
        );
        assertTrue(ex.getMessage().contains("COMPLETED"));
    }

    @Test
    @DisplayName("T47: Candidate cannot respond to an offer that has been WITHDRAWN")
    void studentCannotRespondToWithdrawnOffer() {
        activeOffer.setStatus("WITHDRAWN");
        when(offerRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(activeOffer));

        OfferResponseRequest responseRequest = new OfferResponseRequest("ACCEPT", 1, "Trying to accept");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            offerService.respondToOffer(1L, responseRequest, 100L)
        );
        assertTrue(ex.getMessage().contains("WITHDRAWN"));
    }
}
