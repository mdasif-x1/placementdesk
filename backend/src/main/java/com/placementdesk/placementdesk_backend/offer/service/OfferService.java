package com.placementdesk.placementdesk_backend.offer.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.offer.dto.IssueOfferRequest;
import com.placementdesk.placementdesk_backend.offer.dto.OfferHistoryResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponseRequest;
import com.placementdesk.placementdesk_backend.offer.dto.ReviseOfferRequest;
import com.placementdesk.placementdesk_backend.offer.dto.SelectedCandidateResponse;
import com.placementdesk.placementdesk_backend.offer.dto.WithdrawOfferRequest;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOfferHistory;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferHistoryRepository;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.springframework.transaction.annotation.Transactional;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service orchestrating placement offer issuance, revisions, and student responses (T45 & T46).
 */
@Service
@RequiredArgsConstructor
public class OfferService {

    private static final Logger log = LoggerFactory.getLogger(OfferService.class);

    private final PlacementOfferRepository offerRepository;
    private final PlacementOfferHistoryRepository historyRepository;
    private final DriveDraftRepository driveRepository;
    private final DriveRoundRepository roundRepository;
    private final DriveRoundResultRepository resultRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository profileRepository;
    private final InAppNotificationRepository notificationRepository;

    /**
     * Retrieves all candidates qualified in the final round of a drive, alongside their offer issuance status.
     */
    @Transactional(readOnly = true)
    public List<SelectedCandidateResponse> getSelectedCandidates(Long driveId) {
        DriveDraft drive = driveRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + driveId));

        List<DriveRound> rounds = roundRepository.findByDrive_IdOrderByRoundSequenceAsc(drive.getId());
        if (rounds.isEmpty()) {
            return List.of();
        }

        DriveRound finalRound = rounds.get(rounds.size() - 1);
        List<DriveRoundResult> qualifiedResults = resultRepository.findByRound_IdAndStatus(finalRound.getId(), "QUALIFIED");
        if (qualifiedResults.isEmpty()) {
            return List.of();
        }

        Set<Long> studentIds = qualifiedResults.stream()
            .map(r -> r.getStudent().getId())
            .collect(Collectors.toSet());

        Map<Long, StudentProfile> profileMap = profileRepository.findByUser_IdIn(studentIds).stream()
            .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity(), (a, b) -> a));

        List<SelectedCandidateResponse> candidates = new ArrayList<>();
        for (DriveRoundResult res : qualifiedResults) {
            User student = res.getStudent();
            StudentProfile profile = profileMap.get(student.getId());
            String fullName = profile != null ? profile.getFullName() : student.getEmail();
            String rollNumber = profile != null ? profile.getRollNumber() : "—";

            Optional<PlacementOffer> offerOpt = offerRepository.findByDrive_IdAndStudent_Id(drive.getId(), student.getId());

            boolean hasActiveOffer = offerOpt.isPresent() &&
                ("ISSUED".equalsIgnoreCase(offerOpt.get().getStatus()) || "ACCEPTED".equalsIgnoreCase(offerOpt.get().getStatus()));

            candidates.add(new SelectedCandidateResponse(
                student.getId(),
                fullName,
                rollNumber,
                student.getEmail(),
                finalRound.getId(),
                finalRound.getName(),
                finalRound.getRoundSequence(),
                res.getStatus(),
                res.getScore(),
                hasActiveOffer,
                offerOpt.map(PlacementOffer::getId).orElse(null),
                offerOpt.map(PlacementOffer::getStatus).orElse(null),
                offerOpt.map(PlacementOffer::getVersion).orElse(null)
            ));
        }

        return candidates;
    }

    /**
     * Issues an official offer to a candidate who qualified in the final round of the drive (T45).
     */
    @Transactional
    public OfferResponse issueOffer(IssueOfferRequest request, Long tpoUserId) {
        User tpo = userRepository.findById(tpoUserId)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found: " + tpoUserId));

        DriveDraft drive = driveRepository.findById(request.driveId())
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + request.driveId()));

        if ("COMPLETED".equalsIgnoreCase(drive.getStatus()) || "CANCELLED".equalsIgnoreCase(drive.getStatus())) {
            throw new IllegalStateException("Cannot issue offers for a " + drive.getStatus() + " drive");
        }

        User student = userRepository.findById(request.studentId())
            .orElseThrow(() -> new IllegalArgumentException("Student not found: " + request.studentId()));

        if (!"APPROVED".equalsIgnoreCase(student.getAccountState())) {
            throw new IllegalStateException("Cannot issue offer: Student account is not APPROVED (state: " + student.getAccountState() + ")");
        }

        // 1. Verify candidate is QUALIFIED in the final round of the drive (T45 core verification)
        List<DriveRound> rounds = roundRepository.findByDrive_IdOrderByRoundSequenceAsc(drive.getId());
        if (rounds.isEmpty()) {
            throw new IllegalStateException("Drive has no configured interview rounds");
        }
        DriveRound finalRound = rounds.get(rounds.size() - 1);
        DriveRoundResult finalResult = resultRepository.findByRound_IdAndStudent_Id(finalRound.getId(), student.getId())
            .orElseThrow(() -> new IllegalStateException("Student has no evaluation result recorded in final round '" + finalRound.getName() + "'"));

        if (!"QUALIFIED".equalsIgnoreCase(finalResult.getStatus())) {
            throw new IllegalStateException("Cannot issue offer: Student is not QUALIFIED in final round '" + finalRound.getName() + "' (current status: " + finalResult.getStatus() + ")");
        }

        // 2. Enforce duplicate active offer rule
        Optional<PlacementOffer> existingOpt = offerRepository.findByDrive_IdAndStudent_Id(drive.getId(), student.getId());
        if (existingOpt.isPresent()) {
            PlacementOffer existing = existingOpt.get();
            if ("ISSUED".equalsIgnoreCase(existing.getStatus()) || "ACCEPTED".equalsIgnoreCase(existing.getStatus())) {
                throw new IllegalStateException("An active offer already exists for candidate in this drive (Status: " + existing.getStatus() + ", Version: " + existing.getVersion() + "). Use offer revision to update terms.");
            }
        }

        if (request.expiresAt() == null || !request.expiresAt().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Offer expiry date must be strictly in the future");
        }

        PlacementOffer offer;
        if (existingOpt.isPresent()) {
            // Re-activate previously terminated/expired offer as a new version
            offer = existingOpt.get();
            offer.setVersion(offer.getVersion() + 1);
        } else {
            offer = new PlacementOffer();
            offer.setDrive(drive);
            offer.setStudent(student);
            offer.setVersion(1);
        }

        offer.setRoleDesignation(request.roleDesignation().trim());
        offer.setCompensationText(request.compensationText().trim());
        offer.setCtcAmount(request.ctcAmount());
        offer.setBaseSalary(request.baseSalary());
        offer.setBonusAmount(request.bonusAmount());
        offer.setJoiningLocation(request.joiningLocation());
        offer.setTentativeJoiningDate(request.tentativeJoiningDate());
        offer.setOfferLetterText(request.offerLetterText());
        offer.setOfferCategory(request.offerCategory() != null ? request.offerCategory().trim() : "REGULAR");
        offer.setExpiresAt(request.expiresAt());
        offer.setStatus("ISSUED");
        offer.setResponseAt(null);
        offer.setResponseNotes(null);
        offer.setIssuedBy(tpo);

        PlacementOffer savedOffer = offerRepository.save(offer);

        // Record in audit history
        PlacementOfferHistory history = new PlacementOfferHistory(
            savedOffer,
            savedOffer.getVersion(),
            savedOffer.getRoleDesignation(),
            savedOffer.getCompensationText(),
            savedOffer.getCtcAmount(),
            savedOffer.getExpiresAt(),
            "ISSUED",
            "ISSUED",
            tpo,
            "TPO",
            request.notes()
        );
        historyRepository.save(history);

        // Enqueue student in-app notification
        String companyName = drive.getCompany() != null ? drive.getCompany().getName() : "Company";
        InAppNotification notif = new InAppNotification(
            student,
            "Placement Offer: " + companyName,
            "Congratulations! You have received a placement offer from " + companyName + " for the role of " + savedOffer.getRoleDesignation() + ". Please review the offer terms and respond by " + savedOffer.getExpiresAt().toLocalDate() + ".",
            "OFFER"
        );
        notificationRepository.save(notif);

        log.info("Issued offer #{} (v{}) to student {} ({}) for drive {}", savedOffer.getId(), savedOffer.getVersion(), student.getId(), student.getEmail(), drive.getId());
        return OfferResponse.from(savedOffer);
    }

    /**
     * Revises an existing offer, creating a new immutable version and resetting student response requirement (T46).
     */
    @Transactional
    public OfferResponse reviseOffer(Long offerId, ReviseOfferRequest request, Long tpoUserId) {
        User tpo = userRepository.findById(tpoUserId)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found: " + tpoUserId));

        PlacementOffer offer = offerRepository.findByIdForUpdate(offerId)
            .orElseThrow(() -> new IllegalArgumentException("Placement offer not found: " + offerId));

        if (offer.getDrive() != null) {
            String driveStatus = offer.getDrive().getStatus();
            if ("COMPLETED".equalsIgnoreCase(driveStatus) || "CANCELLED".equalsIgnoreCase(driveStatus)) {
                throw new IllegalStateException("Cannot revise an offer from a " + driveStatus + " drive");
            }
        }

        if ("WITHDRAWN".equalsIgnoreCase(offer.getStatus())) {
            throw new IllegalStateException("Cannot revise a WITHDRAWN offer");
        }

        if (request.expiresAt() == null || !request.expiresAt().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Revised offer expiry must be strictly in the future");
        }

        // Snapshot current version before revision
        PlacementOfferHistory history = new PlacementOfferHistory(
            offer,
            offer.getVersion(),
            offer.getRoleDesignation(),
            offer.getCompensationText(),
            offer.getCtcAmount(),
            offer.getExpiresAt(),
            offer.getStatus(),
            "REVISED",
            tpo,
            "TPO",
            request.revisionReason().trim()
        );
        historyRepository.save(history);

        // Increment version and reset response state
        offer.setVersion(offer.getVersion() + 1);
        offer.setRoleDesignation(request.roleDesignation().trim());
        offer.setCompensationText(request.compensationText().trim());
        offer.setCtcAmount(request.ctcAmount());
        offer.setBaseSalary(request.baseSalary());
        offer.setBonusAmount(request.bonusAmount());
        offer.setJoiningLocation(request.joiningLocation());
        offer.setTentativeJoiningDate(request.tentativeJoiningDate());
        offer.setOfferLetterText(request.offerLetterText());
        if (request.offerCategory() != null) {
            offer.setOfferCategory(request.offerCategory().trim());
        }
        offer.setExpiresAt(request.expiresAt());
        offer.setStatus("ISSUED");
        offer.setResponseAt(null);
        offer.setResponseNotes(null);

        PlacementOffer savedOffer = offerRepository.save(offer);

        // Notify only the affected student (T46 handbook requirement)
        String companyName = offer.getDrive() != null && offer.getDrive().getCompany() != null
            ? offer.getDrive().getCompany().getName() : "Company";
        InAppNotification notif = new InAppNotification(
            offer.getStudent(),
            "Offer Revised: " + companyName + " (Version " + savedOffer.getVersion() + ")",
            "Your placement offer from " + companyName + " has been revised to Version " + savedOffer.getVersion() + ". Reason: " + request.revisionReason() + ". Please review and submit your updated response.",
            "OFFER"
        );
        notificationRepository.save(notif);

        log.info("Revised offer #{} to version {} by TPO {}", offerId, savedOffer.getVersion(), tpo.getEmail());
        return OfferResponse.from(savedOffer);
    }

    /**
     * TPO withdraws an issued or accepted offer with mandatory reason and audit history (T47).
     */
    @Transactional
    public OfferResponse withdrawOffer(Long offerId, WithdrawOfferRequest request, Long tpoUserId) {
        if (request == null || request.withdrawalReason() == null || request.withdrawalReason().trim().isBlank()) {
            throw new IllegalArgumentException("Withdrawal reason is mandatory and cannot be blank");
        }

        User tpo = userRepository.findById(tpoUserId)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found: " + tpoUserId));

        PlacementOffer offer = offerRepository.findByIdForUpdate(offerId)
            .orElseThrow(() -> new IllegalArgumentException("Placement offer not found: " + offerId));

        if (offer.getDrive() != null) {
            String driveStatus = offer.getDrive().getStatus();
            if ("COMPLETED".equalsIgnoreCase(driveStatus) || "CANCELLED".equalsIgnoreCase(driveStatus)) {
                throw new IllegalStateException("Cannot withdraw an offer from a " + driveStatus + " drive");
            }
        }

        String currentStatus = offer.getStatus();
        if ("WITHDRAWN".equalsIgnoreCase(currentStatus)) {
            throw new IllegalStateException("Offer has already been withdrawn");
        }
        if ("REJECTED".equalsIgnoreCase(currentStatus)) {
            throw new IllegalStateException("Cannot withdraw an offer that was rejected by the student");
        }
        if ("EXPIRED".equalsIgnoreCase(currentStatus) || offer.isExpired()) {
            throw new IllegalStateException("Cannot withdraw an expired offer");
        }

        // Permitted states: ISSUED, DEFERRED, and ACCEPTED
        if (!"ISSUED".equalsIgnoreCase(currentStatus) && !"DEFERRED".equalsIgnoreCase(currentStatus) && !"ACCEPTED".equalsIgnoreCase(currentStatus)) {
            throw new IllegalStateException("Cannot withdraw an offer in status: " + currentStatus);
        }

        // If offer was already accepted, require explicit confirmation
        if ("ACCEPTED".equalsIgnoreCase(currentStatus)) {
            if (!Boolean.TRUE.equals(request.confirmAcceptedWithdrawal())) {
                throw new IllegalStateException("Withdrawing an accepted offer requires explicit confirmation");
            }
        }

        offer.setStatus("WITHDRAWN");
        offer.setWithdrawnAt(LocalDateTime.now());
        offer.setWithdrawalReason(request.withdrawalReason().trim());

        PlacementOffer savedOffer = offerRepository.save(offer);

        // Record audit history snapshot
        PlacementOfferHistory history = new PlacementOfferHistory(
            savedOffer,
            savedOffer.getVersion(),
            savedOffer.getRoleDesignation(),
            savedOffer.getCompensationText(),
            savedOffer.getCtcAmount(),
            savedOffer.getExpiresAt(),
            "WITHDRAWN",
            "WITHDRAWN",
            tpo,
            "TPO",
            request.withdrawalReason().trim()
        );
        historyRepository.save(history);

        // Enqueue student notification
        String companyName = offer.getDrive() != null && offer.getDrive().getCompany() != null
            ? offer.getDrive().getCompany().getName() : "Company";
        InAppNotification notif = new InAppNotification(
            offer.getStudent(),
            "Offer Withdrawn: " + companyName,
            "Your placement offer for " + offer.getRoleDesignation() + " at " + companyName + " has been withdrawn by the Placement Office. Reason: " + request.withdrawalReason().trim(),
            "OFFER"
        );
        notificationRepository.save(notif);

        log.info("Offer #{} withdrawn by TPO {} (student={}, previousStatus={})",
            offerId, tpo.getEmail(), offer.getStudent().getId(), currentStatus);

        return OfferResponse.from(savedOffer);
    }

    /**
     * Candidate responds to an offer with ACCEPT, REJECT, or DEFER under version & deadline checks (T46).
     */
    @Transactional
    public OfferResponse respondToOffer(Long offerId, OfferResponseRequest request, Long studentUserId) {
        PlacementOffer offer = offerRepository.findByIdForUpdate(offerId)
            .orElseThrow(() -> new IllegalArgumentException("Placement offer not found: " + offerId));

        if (!offer.getStudent().getId().equals(studentUserId)) {
            throw new AccessDeniedException("Access denied: You can only respond to your own placement offers");
        }

        // 1. Expiry Check
        if (offer.isExpired() || (offer.getExpiresAt() != null && LocalDateTime.now().isAfter(offer.getExpiresAt()))) {
            if (!"EXPIRED".equalsIgnoreCase(offer.getStatus())) {
                offer.setStatus("EXPIRED");
                offerRepository.save(offer);
            }
            throw new IllegalStateException("Offer has expired on " + offer.getExpiresAt() + " and cannot be accepted or responded to");
        }

        // 2. Status Check
        if (!"ISSUED".equalsIgnoreCase(offer.getStatus()) && !"DEFERRED".equalsIgnoreCase(offer.getStatus())) {
            throw new IllegalStateException("Offer cannot be responded to in status: " + offer.getStatus());
        }

        // 3. Optimistic Concurrency & Stale Version Check
        if (!offer.getVersion().equals(request.offerVersion())) {
            throw new IllegalStateException("Offer version mismatch: You responded to version " + request.offerVersion() +
                ", but the offer has been revised to version " + offer.getVersion() + ". Please refresh and review latest terms.");
        }

        String action = request.action().trim().toUpperCase();
        String targetStatus;
        switch (action) {
            case "ACCEPT" -> targetStatus = "ACCEPTED";
            case "REJECT" -> targetStatus = "REJECTED";
            case "DEFER" -> targetStatus = "DEFERRED";
            default -> throw new IllegalArgumentException("Invalid offer response action: " + action);
        }

        offer.setStatus(targetStatus);
        offer.setResponseAt(LocalDateTime.now());
        offer.setResponseNotes(request.notes() != null ? request.notes().trim() : null);

        PlacementOffer savedOffer = offerRepository.save(offer);

        // Record response event in audit history
        PlacementOfferHistory history = new PlacementOfferHistory(
            savedOffer,
            savedOffer.getVersion(),
            savedOffer.getRoleDesignation(),
            savedOffer.getCompensationText(),
            savedOffer.getCtcAmount(),
            savedOffer.getExpiresAt(),
            targetStatus,
            action,
            offer.getStudent(),
            "STUDENT",
            request.notes()
        );
        historyRepository.save(history);

        log.info("Student {} submitted response '{}' for offer #{} (v{})", studentUserId, action, offerId, savedOffer.getVersion());
        return OfferResponse.from(savedOffer);
    }

    /**
     * Retrieves all offers for the authenticated student, lazily expiring any whose deadline elapsed.
     */
    @Transactional
    public List<OfferResponse> getStudentOffers(Long studentUserId) {
        return getStudentOffers(studentUserId, 0, 50);
    }

    @Transactional
    public List<OfferResponse> getStudentOffers(Long studentUserId, int page, int size) {
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);

        List<PlacementOffer> offers = offerRepository.findByStudent_IdOrderByCreatedAtDesc(studentUserId, pageable);
        LocalDateTime now = LocalDateTime.now();

        List<OfferResponse> responses = new ArrayList<>();
        for (PlacementOffer offer : offers) {
            if ("ISSUED".equalsIgnoreCase(offer.getStatus()) && offer.getExpiresAt() != null && now.isAfter(offer.getExpiresAt())) {
                offer.setStatus("EXPIRED");
                offerRepository.save(offer);
            }
            responses.add(OfferResponse.from(offer));
        }

        return responses;
    }

    /**
     * Retrieves single offer details for a student, verifying candidate ownership.
     */
    @Transactional
    public OfferResponse getOfferByIdForStudent(Long offerId, Long studentUserId) {
        PlacementOffer offer = offerRepository.findById(offerId)
            .orElseThrow(() -> new IllegalArgumentException("Offer not found: " + offerId));

        if (!offer.getStudent().getId().equals(studentUserId)) {
            throw new AccessDeniedException("Access denied: You can only view your own placement offers");
        }

        if ("ISSUED".equalsIgnoreCase(offer.getStatus()) && offer.getExpiresAt() != null && LocalDateTime.now().isAfter(offer.getExpiresAt())) {
            offer.setStatus("EXPIRED");
            offerRepository.save(offer);
        }

        return OfferResponse.from(offer);
    }

    /**
     * Retrieves single offer details for TPO.
     */
    @Transactional(readOnly = true)
    public OfferResponse getOfferByIdForTpo(Long offerId) {
        PlacementOffer offer = offerRepository.findById(offerId)
            .orElseThrow(() -> new IllegalArgumentException("Offer not found: " + offerId));
        return OfferResponse.from(offer);
    }

    /**
     * Retrieves paginated offers for TPO with optional drive and status filtering.
     */
    @Transactional(readOnly = true)
    public Page<OfferResponse> getOffersForTpo(Long driveId, String status, Pageable pageable) {
        Page<PlacementOffer> page;
        boolean hasDrive = driveId != null && driveId > 0;
        boolean hasStatus = status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status);

        if (hasDrive && hasStatus) {
            page = offerRepository.findByDrive_IdAndStatus(driveId, status.trim().toUpperCase(), pageable);
        } else if (hasDrive) {
            page = offerRepository.findByDrive_Id(driveId, pageable);
        } else if (hasStatus) {
            page = offerRepository.findByStatus(status.trim().toUpperCase(), pageable);
        } else {
            page = offerRepository.findAll(pageable);
        }

        return page.map(OfferResponse::from);
    }

    /**
     * Retrieves full version and audit history for an offer.
     */
    @Transactional(readOnly = true)
    public List<OfferHistoryResponse> getOfferHistory(Long offerId) {
        if (!offerRepository.existsById(offerId)) {
            throw new IllegalArgumentException("Offer not found: " + offerId);
        }
        return historyRepository.findByOffer_IdOrderByVersionDesc(offerId)
            .stream()
            .map(OfferHistoryResponse::from)
            .toList();
    }

    /**
     * Retrieves full version history for a student's offer, enforcing ownership.
     */
    @Transactional(readOnly = true)
    public List<OfferHistoryResponse> getOfferHistoryForStudent(Long offerId, Long studentUserId) {
        PlacementOffer offer = offerRepository.findById(offerId)
            .orElseThrow(() -> new IllegalArgumentException("Offer not found: " + offerId));

        if (!offer.getStudent().getId().equals(studentUserId)) {
            throw new AccessDeniedException("Access denied: You can only view history for your own offers");
        }

        return historyRepository.findByOffer_IdOrderByVersionDesc(offerId)
            .stream()
            .map(OfferHistoryResponse::from)
            .toList();
    }

    /**
     * Background cron running every 10 minutes to transition elapsed ISSUED offers to EXPIRED status (T46).
     */
    @Scheduled(cron = "0 */10 * * * *")
    @Transactional
    public void expirePendingOffers() {
        LocalDateTime now = LocalDateTime.now();
        List<PlacementOffer> expiredOffers = offerRepository.findByStatusAndExpiresAtBefore("ISSUED", now);

        if (expiredOffers.isEmpty()) {
            return;
        }

        log.info("Executing scheduled offer expiry sweep: found {} expired offers", expiredOffers.size());
        for (PlacementOffer offer : expiredOffers) {
            offer.setStatus("EXPIRED");
            offerRepository.save(offer);

            PlacementOfferHistory history = new PlacementOfferHistory(
                offer,
                offer.getVersion(),
                offer.getRoleDesignation(),
                offer.getCompensationText(),
                offer.getCtcAmount(),
                offer.getExpiresAt(),
                "EXPIRED",
                "EXPIRED",
                offer.getIssuedBy(),
                "SYSTEM",
                "Automatic expiry: offer response deadline passed"
            );
            historyRepository.save(history);
        }
    }
}
