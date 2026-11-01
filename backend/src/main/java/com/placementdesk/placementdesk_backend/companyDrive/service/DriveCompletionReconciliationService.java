package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.ChecklistItem;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CompleteDriveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveCompletionReadinessResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveSummaryStats;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveLifecycleAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveLifecycleAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveReviewWorkItemRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service orchestrating cross-module consistency checks and drive completion (T48).
 * Reconciles applications, rounds, evaluation results, interview sessions, and placement offers.
 *
 * CRITICAL INVARIANT: Zero mutation of drive_round_results. Interview-session operational
 * states remain strictly decoupled from academic round outcomes.
 */
@Service
@RequiredArgsConstructor
public class DriveCompletionReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(DriveCompletionReconciliationService.class);

    private final DriveDraftRepository driveRepository;
    private final DriveRoundRepository roundRepository;
    private final DriveRoundResultRepository resultRepository;
    private final DriveReviewWorkItemRepository reviewWorkItemRepository;
    private final DriveApplicationRepository applicationRepository;
    private final InterviewSessionRepository sessionRepository;
    private final PlacementOfferRepository offerRepository;
    private final DriveLifecycleAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    /**
     * Evaluates cross-module readiness checklist for completing a placement drive (T48).
     */
    @Transactional(readOnly = true)
    public DriveCompletionReadinessResponse checkReadiness(Long driveId) {
        DriveDraft drive = driveRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + driveId));

        String companyName = drive.getCompany() != null ? drive.getCompany().getName() : "—";
        String driveTitle = drive.getTitle() != null ? drive.getTitle() : drive.getRole();
        String status = drive.getStatus();

        List<ChecklistItem> items = new ArrayList<>();

        // -------------------------------------------------------------
        // 1. DRIVE LIFECYCLE CHECKS
        // -------------------------------------------------------------
        if ("COMPLETED".equalsIgnoreCase(status)) {
            items.add(new ChecklistItem(
                "DRIVE",
                "Drive Lifecycle State",
                "BLOCKING",
                "Drive is already marked COMPLETED.",
                "Completed drives cannot be re-completed without administrative reset."
            ));
        } else if ("CANCELLED".equalsIgnoreCase(status)) {
            items.add(new ChecklistItem(
                "DRIVE",
                "Drive Lifecycle State",
                "BLOCKING",
                "Drive has been CANCELLED.",
                "Cancelled drives cannot be marked completed."
            ));
        } else if ("DRAFT".equalsIgnoreCase(status)) {
            items.add(new ChecklistItem(
                "DRIVE",
                "Drive Lifecycle State",
                "BLOCKING",
                "Drive is in DRAFT state.",
                "Drives must be published and executed before they can be completed."
            ));
        } else {
            items.add(new ChecklistItem(
                "DRIVE",
                "Drive Lifecycle State",
                "PASSED",
                "Drive is active (" + status + ") and eligible for completion.",
                "Status: " + status
            ));
        }

        // -------------------------------------------------------------
        // 2. ROUNDS & PUBLICATION CHECKS
        // -------------------------------------------------------------
        List<DriveRound> rounds = roundRepository.findByDrive_IdOrderByRoundSequenceAsc(driveId);
        if (rounds.isEmpty()) {
            items.add(new ChecklistItem(
                "ROUNDS",
                "Evaluation Rounds Configuration",
                "BLOCKING",
                "No evaluation rounds configured for this drive.",
                "A drive must have at least one completed evaluation round."
            ));
        } else {
            boolean allPublished = true;
            List<String> unpublishedRounds = new ArrayList<>();
            for (DriveRound round : rounds) {
                if (!round.isResultsPublished() || !"COMPLETED".equalsIgnoreCase(round.getStatus())) {
                    allPublished = false;
                    unpublishedRounds.add("Round " + round.getRoundSequence() + " (" + round.getName() + ")");
                }
            }

            if (!allPublished) {
                items.add(new ChecklistItem(
                    "ROUNDS",
                    "Round Results Publication",
                    "BLOCKING",
                    "Unpublished round results: " + String.join(", ", unpublishedRounds),
                    "All rounds must have results published and status marked COMPLETED."
                ));
            } else {
                items.add(new ChecklistItem(
                    "ROUNDS",
                    "Round Results Publication",
                    "PASSED",
                    "All " + rounds.size() + " evaluation round(s) have published results.",
                    "All rounds completed in sequence."
                ));
            }
        }

        // -------------------------------------------------------------
        // 3. CANDIDATE EVALUATION RESULTS CHECKS
        // -------------------------------------------------------------
        long pendingResultsCount = resultRepository.countByRound_Drive_IdAndStatus(driveId, "PENDING");
        if (pendingResultsCount > 0) {
            items.add(new ChecklistItem(
                "RESULTS",
                "Pending Evaluation Results",
                "BLOCKING",
                "Found " + pendingResultsCount + " pending round result(s) awaiting qualification or rejection.",
                "All student participants must receive final QUALIFIED or REJECTED statuses."
            ));
        } else {
            items.add(new ChecklistItem(
                "RESULTS",
                "Pending Evaluation Results",
                "PASSED",
                "No pending evaluation results.",
                "All student participant results have been evaluated."
            ));
        }

        long pendingReviewsCount = reviewWorkItemRepository.countByDrive_IdAndStatus(driveId, "PENDING");
        if (pendingReviewsCount > 0) {
            items.add(new ChecklistItem(
                "RESULTS",
                "Result Reconciliation Review Queue",
                "BLOCKING",
                "Found " + pendingReviewsCount + " unresolved discrepancy item(s) in review queue.",
                "All result discrepancies must be resolved or dismissed before drive completion."
            ));
        } else {
            items.add(new ChecklistItem(
                "RESULTS",
                "Result Reconciliation Review Queue",
                "PASSED",
                "Review queue is clear of unresolved discrepancies.",
                "No outstanding result reconciliation work items."
            ));
        }

        // -------------------------------------------------------------
        // 4. INTERVIEW SESSIONS & SCHEDULING CHECKS
        // -------------------------------------------------------------
        List<InterviewSession> activeSessions = sessionRepository.findActiveSessionsByDriveId(driveId);
        if (!activeSessions.isEmpty()) {
            items.add(new ChecklistItem(
                "SCHEDULES",
                "Active Interview Sessions",
                "BLOCKING",
                "Found " + activeSessions.size() + " active interview session(s) still in progress or scheduled.",
                "All interview sessions must reach terminal states (COMPLETED, ABSENT, or cancelled allocation)."
            ));
        } else {
            items.add(new ChecklistItem(
                "SCHEDULES",
                "Active Interview Sessions",
                "PASSED",
                "All interview sessions are concluded or resolved.",
                "No ongoing or waiting placement-day sessions."
            ));
        }

        // -------------------------------------------------------------
        // 5. PLACEMENT OFFERS & CANDIDATE DECISION CHECKS
        // -------------------------------------------------------------
        List<PlacementOffer> offers = offerRepository.findByDrive_Id(driveId);
        int finalQualifiedCount = 0;
        if (!rounds.isEmpty()) {
            DriveRound finalRound = rounds.get(rounds.size() - 1);
            finalQualifiedCount = resultRepository.findByRound_IdAndStatus(finalRound.getId(), "QUALIFIED").size();
        }

        long pendingActiveOffers = 0;
        List<String> pendingOfferDetails = new ArrayList<>();
        for (PlacementOffer off : offers) {
            if ("ISSUED".equalsIgnoreCase(off.getStatus())) {
                if (!off.isExpired() && (off.getExpiresAt() == null || off.getExpiresAt().isAfter(LocalDateTime.now()))) {
                    pendingActiveOffers++;
                    String candName = off.getStudent() != null ? off.getStudent().getEmail() : "Candidate #" + off.getId();
                    pendingOfferDetails.add(candName + " (expires " + off.getExpiresAt() + ")");
                }
            }
        }

        if (pendingActiveOffers > 0) {
            items.add(new ChecklistItem(
                "OFFERS",
                "Pending Active Offers",
                "BLOCKING",
                "Found " + pendingActiveOffers + " active offer(s) awaiting student response: " + String.join(", ", pendingOfferDetails),
                "Active offers must be accepted, declined, deferred, expired, or withdrawn before drive completion."
            ));
        } else {
            items.add(new ChecklistItem(
                "OFFERS",
                "Pending Active Offers",
                "PASSED",
                "No unresolved active offers pending candidate response.",
                "All issued offers have concluded or reached final decision."
            ));
        }

        if (finalQualifiedCount > offers.size()) {
            int unoffered = finalQualifiedCount - offers.size();
            items.add(new ChecklistItem(
                "OFFERS",
                "Qualified Candidates Offer Coverage",
                "WARNING",
                unoffered + " candidate(s) qualified final round but were not issued formal offers.",
                "Verify whether all selected students were intended to receive formal offers."
            ));
        }

        // -------------------------------------------------------------
        // AGGREGATE SUMMARY STATS & OVERALL READINESS
        // -------------------------------------------------------------
        int blockingCount = (int) items.stream().filter(i -> "BLOCKING".equals(i.status())).count();
        int warningCount = (int) items.stream().filter(i -> "WARNING".equals(i.status())).count();
        boolean canComplete = (blockingCount == 0);

        long totalApps = applicationRepository.countByDrive_Id(driveId);
        long acceptedOffers = offers.stream().filter(o -> "ACCEPTED".equalsIgnoreCase(o.getStatus())).count();
        long rejectedOffers = offers.stream().filter(o -> "REJECTED".equalsIgnoreCase(o.getStatus())).count();
        long deferredOffers = offers.stream().filter(o -> "DEFERRED".equalsIgnoreCase(o.getStatus())).count();
        long withdrawnOffers = offers.stream().filter(o -> "WITHDRAWN".equalsIgnoreCase(o.getStatus())).count();
        long expiredOffers = offers.stream().filter(o -> "EXPIRED".equalsIgnoreCase(o.getStatus()) || (o.isExpired() && !"ACCEPTED".equalsIgnoreCase(o.getStatus()))).count();

        DriveSummaryStats summary = new DriveSummaryStats(
            totalApps,
            rounds.size(),
            finalQualifiedCount,
            offers.size(),
            acceptedOffers,
            rejectedOffers,
            deferredOffers,
            withdrawnOffers,
            expiredOffers,
            pendingActiveOffers
        );

        return new DriveCompletionReadinessResponse(
            driveId,
            driveTitle,
            companyName,
            status,
            canComplete,
            blockingCount,
            warningCount,
            items,
            summary
        );
    }

    /**
     * Executes atomic drive completion after cross-module reconciliation validation (T48).
     * Rejects drive completion if any blocking prerequisites remain unresolved.
     */
    @Transactional
    public DriveCompletionReadinessResponse completeDrive(Long driveId, CompleteDriveRequest request, String actorEmail) {
        DriveDraft drive = driveRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + driveId));

        User actor = userRepository.findByEmail(actorEmail)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found: " + actorEmail));

        // Idempotency: If already COMPLETED, return current state without duplicate mutation
        if ("COMPLETED".equalsIgnoreCase(drive.getStatus())) {
            log.info("Drive #{} is already COMPLETED. Returning idempotent completion report.", driveId);
            return checkReadiness(driveId);
        }

        // Run cross-module reconciliation checks
        DriveCompletionReadinessResponse readiness = checkReadiness(driveId);
        if (!readiness.canComplete()) {
            String blockingMessages = readiness.items().stream()
                .filter(i -> "BLOCKING".equals(i.status()))
                .map(i -> "[" + i.category() + "] " + i.message())
                .collect(Collectors.joining("; "));
            throw new IllegalStateException("Cannot complete drive #" + driveId + ". Prerequisites not met: " + blockingMessages);
        }

        String oldStatus = drive.getStatus();
        drive.setStatus("COMPLETED");
        driveRepository.save(drive);

        String notes = request != null && request.notes() != null && !request.notes().isBlank()
            ? request.notes().trim()
            : "Drive marked COMPLETED after successful cross-module reconciliation";

        DriveLifecycleAuditLog auditLog = new DriveLifecycleAuditLog(
            drive,
            actor,
            "COMPLETED",
            oldStatus,
            "COMPLETED",
            notes,
            null,
            null
        );
        auditLogRepository.save(auditLog);

        log.info("Drive #{} successfully completed by TPO {} (previousStatus={}, applicants={}, offers={})",
            driveId, actorEmail, oldStatus, readiness.summary().totalApplications(), readiness.summary().totalOffers());

        return checkReadiness(driveId);
    }
}
