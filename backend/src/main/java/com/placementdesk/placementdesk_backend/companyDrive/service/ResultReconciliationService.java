package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveReviewWorkItem;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveReviewWorkItemRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class ResultReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ResultReconciliationService.class);

    private static final Set<String> DISQUALIFYING_STATUSES = Set.of("REJECTED", "ABSENT");

    private final DriveDraftRepository driveDraftRepository;
    private final DriveRoundRepository driveRoundRepository;
    private final DriveRoundResultRepository driveRoundResultRepository;
    private final DriveApplicationRepository driveApplicationRepository;
    private final DriveReviewWorkItemRepository driveReviewWorkItemRepository;

    public ResultReconciliationService(
        DriveDraftRepository driveDraftRepository,
        DriveRoundRepository driveRoundRepository,
        DriveRoundResultRepository driveRoundResultRepository,
        DriveApplicationRepository driveApplicationRepository,
        DriveReviewWorkItemRepository driveReviewWorkItemRepository
    ) {
        this.driveDraftRepository = driveDraftRepository;
        this.driveRoundRepository = driveRoundRepository;
        this.driveRoundResultRepository = driveRoundResultRepository;
        this.driveApplicationRepository = driveApplicationRepository;
        this.driveReviewWorkItemRepository = driveReviewWorkItemRepository;
    }

    public record ReconciliationReport(
        int drivesScanned,
        int recordsInspected,
        int discrepanciesDetected,
        int newItemsFlagged,
        int alreadyFlaggedItems
    ) {}

    /**
     * T34: Idempotent and non-destructive reconciliation across all placement drives.
     * Detects impossible state combinations such as rejected earlier-round results with
     * active later-round progressions or contradictory application statuses.
     */
    public ReconciliationReport reconcileAllDrives() {
        List<DriveDraft> drives = driveDraftRepository.findAll();
        int drivesScanned = 0;
        int recordsInspected = 0;
        int discrepanciesDetected = 0;
        int newItemsFlagged = 0;
        int alreadyFlaggedItems = 0;

        for (DriveDraft drive : drives) {
            ReconciliationReport driveReport = reconcileDrive(drive.getId());
            drivesScanned++;
            recordsInspected += driveReport.recordsInspected();
            discrepanciesDetected += driveReport.discrepanciesDetected();
            newItemsFlagged += driveReport.newItemsFlagged();
            alreadyFlaggedItems += driveReport.alreadyFlaggedItems();
        }

        ReconciliationReport totalReport = new ReconciliationReport(
            drivesScanned,
            recordsInspected,
            discrepanciesDetected,
            newItemsFlagged,
            alreadyFlaggedItems
        );

        log.info(
            "Reconciliation cycle complete: {} drive(s) scanned, {} records inspected, {} discrepancies found, {} newly flagged, {} previously open.",
            totalReport.drivesScanned(),
            totalReport.recordsInspected(),
            totalReport.discrepanciesDetected(),
            totalReport.newItemsFlagged(),
            totalReport.alreadyFlaggedItems()
        );

        return totalReport;
    }

    /**
     * Idempotent reconciliation for a specific drive.
     */
    public ReconciliationReport reconcileDrive(Long driveId) {
        DriveDraft drive = driveDraftRepository.findById(driveId).orElse(null);
        if (drive == null) {
            return new ReconciliationReport(0, 0, 0, 0, 0);
        }

        List<DriveRound> rounds = driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(driveId);
        if (rounds.isEmpty()) {
            return new ReconciliationReport(1, 0, 0, 0, 0);
        }

        List<DriveApplication> applications = driveApplicationRepository.findByDrive_IdAndStatusNot(driveId, "WITHDRAWN");
        Map<Long, DriveApplication> appByStudentId = applications.stream()
            .collect(Collectors.toMap(a -> a.getStudent().getId(), Function.identity(), (a, b) -> a));

        int recordsInspected = 0;
        int discrepanciesDetected = 0;
        int newItemsFlagged = 0;
        int alreadyFlaggedItems = 0;

        // Trace candidate outcomes sequentially across rounds
        for (int i = 0; i < rounds.size(); i++) {
            DriveRound round = rounds.get(i);
            if (!round.isResultsPublished()) {
                continue;
            }

            List<DriveRoundResult> results = driveRoundResultRepository.findByRound_Id(round.getId());
            for (DriveRoundResult result : results) {
                recordsInspected++;
                User student = result.getStudent();
                if (student == null) continue;

                DriveApplication app = appByStudentId.get(student.getId());

                if (DISQUALIFYING_STATUSES.contains(result.getStatus())) {
                    // Check 1: Rejected candidate has active/recorded result in subsequent rounds
                    for (int j = i + 1; j < rounds.size(); j++) {
                        DriveRound subRound = rounds.get(j);
                        var subResultOpt = driveRoundResultRepository.findByRound_IdAndStudent_Id(subRound.getId(), student.getId());
                        if (subResultOpt.isPresent()) {
                            discrepanciesDetected++;
                            String issueType = "DOWNSTREAM_DISCREPANCY";
                            boolean alreadyOpen = driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
                                driveId,
                                student.getId(),
                                issueType,
                                DriveReviewWorkItem.STATUS_REQUIRES_REVIEW
                            );

                            if (alreadyOpen) {
                                alreadyFlaggedItems++;
                            } else {
                                DriveReviewWorkItem item = new DriveReviewWorkItem(
                                    drive,
                                    round,
                                    subRound,
                                    student,
                                    app,
                                    issueType,
                                    "Candidate rejected in Round " + round.getRoundSequence() + " (" + round.getName() +
                                    ") but has downstream record in Round " + subRound.getRoundSequence() + " (" + subRound.getName() + ")."
                                );
                                driveReviewWorkItemRepository.save(item);
                                newItemsFlagged++;
                            }
                        }
                    }

                    // Check 2: Rejected candidate application remains in active shortlisted/selected state
                    if (app != null && ("SHORTLISTED".equals(app.getStatus()) || "SELECTED".equals(app.getStatus()))) {
                        discrepanciesDetected++;
                        String issueType = "STATUS_CONTRADICTION";
                        boolean alreadyOpen = driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
                            driveId,
                            student.getId(),
                            issueType,
                            DriveReviewWorkItem.STATUS_REQUIRES_REVIEW
                        );

                        if (alreadyOpen) {
                            alreadyFlaggedItems++;
                        } else {
                            DriveReviewWorkItem item = new DriveReviewWorkItem(
                                drive,
                                round,
                                null,
                                student,
                                app,
                                issueType,
                                "Candidate rejected in Round " + round.getRoundSequence() + " (" + round.getName() +
                                ") but application status remains '" + app.getStatus() + "'."
                            );
                            driveReviewWorkItemRepository.save(item);
                            newItemsFlagged++;
                        }
                    }
                }
            }
        }

        return new ReconciliationReport(1, recordsInspected, discrepanciesDetected, newItemsFlagged, alreadyFlaggedItems);
    }
}
