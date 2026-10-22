package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CreateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundParticipantResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundPreviewResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CorrectRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ResultCorrectionResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ReviewWorkItemResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ResolveReviewItemRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResultCorrection;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveReviewWorkItem;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultCorrectionRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveReviewWorkItemRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.service.JobQueueService;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class DriveRoundService {

    private static final Set<String> ALLOWED_ROUND_TYPES = Set.of(
        "ONLINE_TEST",
        "TECHNICAL_INTERVIEW",
        "HR_INTERVIEW",
        "GROUP_DISCUSSION",
        "APTITUDE_TEST",
        "OTHER"
    );

    private static final Set<String> ALLOWED_RESULT_STATUSES = Set.of(
        "PENDING",
        "QUALIFIED",
        "REJECTED",
        "ON_HOLD",
        "ATTENDED",
        "ABSENT"
    );

    private final DriveDraftRepository driveDraftRepository;
    private final DriveRoundRepository driveRoundRepository;
    private final DriveRoundResultRepository driveRoundResultRepository;
    private final DriveRoundAuditLogRepository driveRoundAuditLogRepository;
    private final DriveApplicationRepository driveApplicationRepository;
    private final com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository driveApplicationAuditLogRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final AcademicRecordRepository academicRecordRepository;
    private final JobQueueService jobQueueService;
    private final DriveRoundResultCorrectionRepository driveRoundResultCorrectionRepository;
    private final DriveReviewWorkItemRepository driveReviewWorkItemRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public DriveRoundService(
        DriveDraftRepository driveDraftRepository,
        DriveRoundRepository driveRoundRepository,
        DriveRoundResultRepository driveRoundResultRepository,
        DriveRoundAuditLogRepository driveRoundAuditLogRepository,
        DriveApplicationRepository driveApplicationRepository,
        com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository driveApplicationAuditLogRepository,
        UserRepository userRepository,
        StudentProfileRepository studentProfileRepository,
        AcademicRecordRepository academicRecordRepository,
        JobQueueService jobQueueService,
        DriveRoundResultCorrectionRepository driveRoundResultCorrectionRepository,
        DriveReviewWorkItemRepository driveReviewWorkItemRepository
    ) {
        this.driveDraftRepository = driveDraftRepository;
        this.driveRoundRepository = driveRoundRepository;
        this.driveRoundResultRepository = driveRoundResultRepository;
        this.driveRoundAuditLogRepository = driveRoundAuditLogRepository;
        this.driveApplicationRepository = driveApplicationRepository;
        this.driveApplicationAuditLogRepository = driveApplicationAuditLogRepository;
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.academicRecordRepository = academicRecordRepository;
        this.jobQueueService = jobQueueService;
        this.driveRoundResultCorrectionRepository = driveRoundResultCorrectionRepository;
        this.driveReviewWorkItemRepository = driveReviewWorkItemRepository;
    }

    public DriveRoundService(
        DriveDraftRepository driveDraftRepository,
        DriveRoundRepository driveRoundRepository,
        DriveRoundResultRepository driveRoundResultRepository,
        DriveRoundAuditLogRepository driveRoundAuditLogRepository,
        DriveApplicationRepository driveApplicationRepository,
        com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository driveApplicationAuditLogRepository,
        UserRepository userRepository,
        StudentProfileRepository studentProfileRepository,
        AcademicRecordRepository academicRecordRepository,
        JobQueueService jobQueueService
    ) {
        this(
            driveDraftRepository,
            driveRoundRepository,
            driveRoundResultRepository,
            driveRoundAuditLogRepository,
            driveApplicationRepository,
            driveApplicationAuditLogRepository,
            userRepository,
            studentProfileRepository,
            academicRecordRepository,
            jobQueueService,
            null,
            null
        );
    }

    @Transactional(readOnly = true)
    public List<DriveRoundResponse> getRoundsForDrive(Long driveId) {
        verifyDriveExists(driveId);
        List<DriveRound> rounds = driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(driveId);
        return rounds.stream()
            .map(this::mapToResponse)
            .toList();
    }

    public DriveRoundResponse createRound(Long driveId, CreateRoundRequest request, String tpoEmail) {
        DriveDraft drive = driveDraftRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + driveId));

        if ("CANCELLED".equals(drive.getStatus()) || "COMPLETED".equals(drive.getStatus())) {
            throw new IllegalStateException("Cannot configure rounds for a " + drive.getStatus() + " drive");
        }

        if (request.roundSequence() == null || request.roundSequence() < 1) {
            throw new IllegalArgumentException("Round sequence must be 1 or greater");
        }

        if (driveRoundRepository.existsByDrive_IdAndRoundSequence(driveId, request.roundSequence())) {
            throw new IllegalArgumentException(
                "Round sequence " + request.roundSequence() + " already exists for this drive"
            );
        }

        String roundType = request.roundType() != null ? request.roundType().trim().toUpperCase() : "";
        if (!ALLOWED_ROUND_TYPES.contains(roundType)) {
            throw new IllegalArgumentException("Invalid round type: " + request.roundType());
        }

        String prerequisite = request.roundSequence() == 1
            ? "SUBMITTED_APPLICATION"
            : "QUALIFIED_PREVIOUS_ROUND";

        DriveRound round = new DriveRound(
            drive,
            request.roundSequence(),
            request.name().trim(),
            roundType,
            request.description() != null ? request.description().trim() : null,
            prerequisite
        );

        DriveRound saved = driveRoundRepository.save(round);

        User tpo = userRepository.findByEmail(tpoEmail).orElse(null);
        if (tpo != null) {
            driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
                saved,
                "CREATED",
                "Created round '" + saved.getName() + "' with sequence " + saved.getRoundSequence(),
                tpo
            ));
        }

        return mapToResponse(saved);
    }

    public DriveRoundResponse updateRound(Long driveId, Long roundId, UpdateRoundRequest request, String tpoEmail) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (round.isResultsPublished()) {
            throw new IllegalStateException("Published result ke baad unsafe round edit blocked ho");
        }

        if (driveRoundResultRepository.existsByRound_Id(roundId)) {
            throw new IllegalStateException("Cannot modify round details after results have been recorded");
        }

        String roundType = request.roundType() != null ? request.roundType().trim().toUpperCase() : "";
        if (!ALLOWED_ROUND_TYPES.contains(roundType)) {
            throw new IllegalArgumentException("Invalid round type: " + request.roundType());
        }

        round.setName(request.name().trim());
        round.setRoundType(roundType);
        round.setDescription(request.description() != null ? request.description().trim() : null);

        DriveRound updated = driveRoundRepository.save(round);

        User tpo = userRepository.findByEmail(tpoEmail).orElse(null);
        if (tpo != null) {
            driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
                updated,
                "UPDATED",
                "Updated round details to '" + updated.getName() + "' (" + updated.getRoundType() + ")",
                tpo
            ));
        }

        return mapToResponse(updated);
    }

    public void deleteRound(Long driveId, Long roundId, String tpoEmail) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (round.isResultsPublished() || driveRoundResultRepository.existsByRound_Id(roundId)) {
            throw new IllegalStateException("Cannot delete round after results have been recorded or published");
        }

        long subsequentRounds = driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(driveId).stream()
            .filter(r -> r.getRoundSequence() > round.getRoundSequence())
            .count();
        if (subsequentRounds > 0) {
            throw new IllegalStateException("Cannot delete round while subsequent rounds exist in sequence");
        }

        User tpo = userRepository.findByEmail(tpoEmail).orElse(null);
        if (tpo != null) {
            driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
                round,
                "DELETED",
                "Deleted round '" + round.getName() + "' (sequence " + round.getRoundSequence() + ")",
                tpo
            ));
        }

        driveRoundRepository.delete(round);
    }

    @Transactional(readOnly = true)
    public List<RoundParticipantResponse> getParticipantsForRound(Long driveId, Long roundId) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        List<User> eligibleStudents;
        Map<Long, DriveApplication> applicationByStudentId = driveApplicationRepository
            .findByDrive_IdAndStatusNot(driveId, "WITHDRAWN")
            .stream()
            .collect(Collectors.toMap(
                app -> app.getStudent().getId(),
                Function.identity(),
                (existing, replacement) -> existing
            ));

        if (round.getRoundSequence() == 1) {
            // Round 1: All submitted applicants who have not withdrawn
            eligibleStudents = applicationByStudentId.values().stream()
                .map(DriveApplication::getStudent)
                .toList();
        } else {
            // Round N (N > 1): ONLY students qualified in Round (N - 1)
            DriveRound previousRound = driveRoundRepository
                .findByDrive_IdAndRoundSequence(driveId, round.getRoundSequence() - 1)
                .orElseThrow(() -> new IllegalStateException(
                    "Previous round (sequence " + (round.getRoundSequence() - 1) + ") not found"
                ));

            List<DriveRoundResult> previousQualified = driveRoundResultRepository
                .findByRound_IdAndStatus(previousRound.getId(), "QUALIFIED");

            eligibleStudents = previousQualified.stream()
                .map(DriveRoundResult::getStudent)
                .filter(u -> applicationByStudentId.containsKey(u.getId()))
                .toList();
        }

        // Fetch existing recorded results for current round
        Map<Long, DriveRoundResult> existingResults = driveRoundResultRepository.findByRound_Id(roundId)
            .stream()
            .collect(Collectors.toMap(r -> r.getStudent().getId(), Function.identity(), (a, b) -> a));

        List<Long> studentIds = eligibleStudents.stream().map(User::getId).toList();
        Map<Long, StudentProfile> profileMap = studentIds.isEmpty() ? Map.of() :
            studentProfileRepository.findByUser_IdIn(studentIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity(), (a, b) -> a));
        Map<Long, AcademicRecord> academicMap = studentIds.isEmpty() ? Map.of() :
            academicRecordRepository.findByStudentProfile_User_IdIn(studentIds).stream()
                .collect(Collectors.toMap(a -> a.getStudentProfile().getUser().getId(), Function.identity(), (a, b) -> a));

        List<RoundParticipantResponse> responses = new ArrayList<>();
        for (User student : eligibleStudents) {
            StudentProfile profile = profileMap.get(student.getId());
            AcademicRecord academic = academicMap.get(student.getId());

            DriveApplication app = applicationByStudentId.get(student.getId());
            DriveRoundResult currentResult = existingResults.get(student.getId());

            String fullName = profile != null && profile.getFullName() != null
                ? profile.getFullName()
                : student.getEmail();
            String rollNumber = profile != null ? profile.getRollNumber() : null;
            String branch = profile != null ? profile.getBranch() : null;
            String batch = profile != null ? profile.getBatch() : null;
            BigDecimal cgpa = academic != null ? academic.getCgpa() : null;

            responses.add(new RoundParticipantResponse(
                student.getId(),
                fullName,
                student.getEmail(),
                rollNumber,
                branch,
                batch,
                cgpa,
                app != null ? app.getId() : null,
                currentResult != null ? currentResult.getStatus() : "PENDING",
                currentResult != null ? currentResult.getScore() : null,
                currentResult != null ? currentResult.getRemarks() : null,
                currentResult != null ? currentResult.getId() : null,
                currentResult != null ? currentResult.getVersion() : null,
                currentResult != null && currentResult.isCorrected()
            ));
        }

        return responses;
    }

    public void recordResults(
        Long driveId,
        Long roundId,
        List<RecordRoundResultRequest> results,
        String tpoEmail
    ) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (round.isResultsPublished()) {
            throw new IllegalStateException("Cannot modify results for a round whose results are already published");
        }

        User tpo = userRepository.findByEmail(tpoEmail)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found"));

        List<RoundParticipantResponse> eligibleParticipants = getParticipantsForRound(driveId, roundId);
        Set<Long> eligibleStudentIds = eligibleParticipants.stream()
            .map(RoundParticipantResponse::studentId)
            .collect(Collectors.toSet());

        Map<Long, DriveRoundResult> existingResults = driveRoundResultRepository.findByRound_Id(roundId)
            .stream()
            .collect(Collectors.toMap(r -> r.getStudent().getId(), Function.identity(), (a, b) -> a));

        for (RecordRoundResultRequest item : results) {
            if (!eligibleStudentIds.contains(item.studentId())) {
                throw new IllegalArgumentException(
                    "Student ID " + item.studentId() + " is not an eligible participant for Round " + round.getRoundSequence()
                );
            }

            String status = item.status() != null ? item.status().trim().toUpperCase() : "PENDING";
            if (!ALLOWED_RESULT_STATUSES.contains(status)) {
                throw new IllegalArgumentException("Invalid qualification status: " + item.status());
            }

            DriveRoundResult result = existingResults.get(item.studentId());
            if (result == null) {
                User student = userRepository.findById(item.studentId())
                    .orElseThrow(() -> new IllegalArgumentException("Student not found: " + item.studentId()));

                result = new DriveRoundResult(
                    round,
                    student,
                    status,
                    item.score() != null ? item.score().trim() : null,
                    item.remarks() != null ? item.remarks().trim() : null,
                    tpo
                );
            } else {
                result.setStatus(status);
                result.setScore(item.score() != null ? item.score().trim() : null);
                result.setRemarks(item.remarks() != null ? item.remarks().trim() : null);
                result.setEnteredBy(tpo);
            }
            driveRoundResultRepository.save(result);
        }

        round.setStatus("IN_PROGRESS");
        driveRoundRepository.save(round);

        driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
            round,
            "RESULTS_RECORDED",
            "Recorded/updated results for " + results.size() + " participant(s)",
            tpo
        ));
    }

    public DriveRoundResponse publishRoundResults(Long driveId, Long roundId, String tpoEmail) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (round.isResultsPublished()) {
            throw new IllegalStateException("Round results are already published");
        }

        // Prevent out-of-order publish: Round N can only be published if Round (N - 1) is already published
        if (round.getRoundSequence() > 1) {
            DriveRound previousRound = driveRoundRepository
                .findByDrive_IdAndRoundSequence(driveId, round.getRoundSequence() - 1)
                .orElseThrow(() -> new IllegalStateException(
                    "Previous round (sequence " + (round.getRoundSequence() - 1) + ") not found"
                ));

            if (!previousRound.isResultsPublished()) {
                throw new IllegalStateException(
                    "Cannot publish results for Round " + round.getRoundSequence() +
                    " before Round " + previousRound.getRoundSequence() + " results are published"
                );
            }
        }

        long recordedCount = driveRoundResultRepository.countByRound_Id(roundId);
        if (recordedCount == 0) {
            throw new IllegalStateException("Cannot publish round without any recorded results");
        }

        round.setResultsPublished(true);
        round.setPublishedAt(LocalDateTime.now());
        round.setStatus("COMPLETED");

        DriveRound saved = driveRoundRepository.save(round);

        User tpo = userRepository.findByEmail(tpoEmail).orElse(null);
        if (tpo != null) {
            driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
                saved,
                "RESULTS_PUBLISHED",
                "Published results for round '" + saved.getName() + "' (sequence " + saved.getRoundSequence() + ")",
                tpo
            ));
        }

        // T28: Update application statuses and enqueue candidate notifications after commit
        List<DriveRoundResult> results = driveRoundResultRepository.findByRound_Id(roundId);
        for (DriveRoundResult res : results) {
            if (res.getStudent() != null) {
                driveApplicationRepository.findByDrive_IdAndStudent_Id(driveId, res.getStudent().getId())
                    .ifPresent(app -> {
                        String oldStatus = app.getStatus();
                        String newStatus = null;
                        if ("REJECTED".equals(res.getStatus())) {
                            newStatus = "REJECTED";
                        } else if ("QUALIFIED".equals(res.getStatus())) {
                            newStatus = "SHORTLISTED";
                        }
                        if (newStatus != null && !newStatus.equals(oldStatus) && !"WITHDRAWN".equals(oldStatus)) {
                            app.setStatus(newStatus);
                            driveApplicationRepository.save(app);
                            if (tpo != null) {
                                com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog appAudit =
                                    new com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog();
                                appAudit.setApplication(app);
                                appAudit.setActor(tpo);
                                appAudit.setEventType("STATUS_CHANGE");
                                appAudit.setFromStatus(oldStatus);
                                appAudit.setToStatus(newStatus);
                                appAudit.setReason("Round " + saved.getRoundSequence() + " results published: " + res.getStatus());
                                driveApplicationAuditLogRepository.save(appAudit);
                            }
                        }
                    });

                if (res.getStudent().getEmail() != null) {
                    String studentEmail = res.getStudent().getEmail();
                    String payload = "{\"to\":\"" + studentEmail + "\",\"subject\":\"Results Published: " + saved.getName() + "\",\"body\":\"Results for round '" + saved.getName() + "' have been published. Your status is: " + res.getStatus() + "\"}";
                    jobQueueService.enqueueAfterCommit("EMAIL", payload, Instant.now());
                }
            }
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public RoundPreviewResponse getRoundPreview(Long driveId, Long roundId) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        long totalParticipants = getParticipantCount(round);
        long shortlistedCount = driveRoundResultRepository.countByRound_IdAndStatus(roundId, "QUALIFIED");
        long rejectedCount = driveRoundResultRepository.countByRound_IdAndStatus(roundId, "REJECTED");
        long onHoldCount = driveRoundResultRepository.countByRound_IdAndStatus(roundId, "ON_HOLD");
        long attendedCount = driveRoundResultRepository.countByRound_IdAndStatus(roundId, "ATTENDED");
        long absentCount = driveRoundResultRepository.countByRound_IdAndStatus(roundId, "ABSENT");
        long pendingCount = driveRoundResultRepository.countByRound_IdAndStatus(roundId, "PENDING");

        long evaluatedCount = shortlistedCount + rejectedCount + onHoldCount + attendedCount + absentCount;
        long unevaluatedCount = Math.max(0, totalParticipants - evaluatedCount);

        List<String> warnings = new ArrayList<>();
        if (unevaluatedCount > 0) {
            warnings.add("Warning: " + unevaluatedCount + " participant(s) still have unevaluated or PENDING status.");
        }
        if (shortlistedCount == 0) {
            warnings.add("Warning: 0 candidates are marked QUALIFIED. No candidates will advance to the subsequent round.");
        }
        if (round.getRoundSequence() > 1) {
            DriveRound prev = driveRoundRepository
                .findByDrive_IdAndRoundSequence(driveId, round.getRoundSequence() - 1)
                .orElse(null);
            if (prev != null && !prev.isResultsPublished()) {
                warnings.add("Warning: Preceding Round " + prev.getRoundSequence() + " results are not yet published. Publishing will be blocked until Round " + prev.getRoundSequence() + " is published.");
            }
        }

        return new RoundPreviewResponse(
            driveId,
            roundId,
            round.getRoundSequence(),
            round.getName(),
            totalParticipants,
            evaluatedCount,
            unevaluatedCount,
            shortlistedCount,
            rejectedCount,
            onHoldCount,
            attendedCount,
            absentCount,
            warnings
        );
    }

    private DriveRoundResponse mapToResponse(DriveRound round) {
        long totalParticipants = getParticipantCount(round);
        long qualifiedCount = driveRoundResultRepository.countByRound_IdAndStatus(round.getId(), "QUALIFIED");
        return DriveRoundResponse.fromEntity(round, totalParticipants, qualifiedCount);
    }

    private long getParticipantCount(DriveRound round) {
        if (round.getRoundSequence() == 1) {
            return driveApplicationRepository
                .findByDrive_IdAndStatusNot(round.getDrive().getId(), "WITHDRAWN")
                .size();
        } else {
            return driveRoundRepository
                .findByDrive_IdAndRoundSequence(round.getDrive().getId(), round.getRoundSequence() - 1)
                .map(prev -> driveRoundResultRepository.countByRound_IdAndStatus(prev.getId(), "QUALIFIED"))
                .orElse(0L);
        }
    }

    public ResultCorrectionResponse correctResult(
        Long driveId,
        Long roundId,
        Long resultId,
        CorrectRoundResultRequest request,
        String tpoEmail
    ) {
        DriveDraft drive = driveDraftRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + driveId));

        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (!round.isResultsPublished()) {
            throw new IllegalStateException("Cannot correct results for an unpublished round. Use result recording instead.");
        }

        User tpo = userRepository.findByEmail(tpoEmail)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found"));

        DriveRoundResult result = driveRoundResultRepository.findById(resultId)
            .orElseThrow(() -> new IllegalArgumentException("Result not found with id: " + resultId));

        if (!result.getRound().getId().equals(roundId)) {
            throw new IllegalArgumentException("Result " + resultId + " does not belong to round " + roundId);
        }

        // Concurrency token / optimistic lock check
        if (request.expectedVersion() != null && !request.expectedVersion().equals(result.getVersion())) {
            throw new IllegalStateException("Stale result version. The result was modified concurrently. Please refresh.");
        }

        String rawReason = request.reason() != null ? request.reason().trim() : "";
        if (rawReason.length() < 5) {
            throw new IllegalArgumentException("Correction reason is mandatory and must be at least 5 characters");
        }

        String newStatus = request.newStatus() != null ? request.newStatus().trim().toUpperCase() : "";
        if (!ALLOWED_RESULT_STATUSES.contains(newStatus)) {
            throw new IllegalArgumentException("Invalid qualification status: " + request.newStatus());
        }

        String oldStatus = result.getStatus();
        if (newStatus.equals(oldStatus)) {
            throw new IllegalArgumentException("New status (" + newStatus + ") must be different from current status");
        }

        User student = result.getStudent();
        String oldScore = result.getScore();
        String newScore = request.newScore() != null && !request.newScore().isBlank()
            ? request.newScore().trim()
            : oldScore;

        int nextVersion = (result.getVersion() != null ? result.getVersion() : 1) + 1;

        // 1. Create immutable historical correction record (T33: Previous published result physically delete na ho)
        DriveRoundResultCorrection correction = new DriveRoundResultCorrection(
            result,
            round,
            student,
            nextVersion,
            oldStatus,
            newStatus,
            oldScore,
            newScore,
            rawReason,
            tpo
        );
        if (driveRoundResultCorrectionRepository != null) {
            driveRoundResultCorrectionRepository.save(correction);
        }

        // 2. Mutate active DriveRoundResult
        result.setStatus(newStatus);
        result.setScore(newScore);
        result.setCorrected(true);
        result.setEnteredBy(tpo);
        driveRoundResultRepository.save(result);

        // 3. Log round audit
        driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
            round,
            "RESULT_CORRECTED",
            "Corrected result for student ID " + student.getId() + " from " + oldStatus + " to " + newStatus + ". Reason: " + rawReason,
            tpo
        ));

        // 4. Recalculate downstream application status and handle invalidation (T33 + T34)
        DriveApplication app = driveApplicationRepository.findByDrive_IdAndStudent_Id(driveId, student.getId()).orElse(null);
        if (app != null && !"WITHDRAWN".equals(app.getStatus())) {
            if ("REJECTED".equals(newStatus) || "ABSENT".equals(newStatus)) {
                // If student is now rejected in round N:
                // Check if they already have results in later rounds (sequence > roundSequence)
                List<DriveRound> subsequentRounds = driveRoundRepository
                    .findByDrive_IdAndRoundSequenceGreaterThanOrderByRoundSequenceAsc(driveId, round.getRoundSequence());

                for (DriveRound subRound : subsequentRounds) {
                    Optional<DriveRoundResult> subResult = driveRoundResultRepository
                        .findByRound_IdAndStudent_Id(subRound.getId(), student.getId());
                    if (subResult.isPresent() && driveReviewWorkItemRepository != null) {
                        // Flag downstream dependency in review work queue (idempotent)
                        boolean alreadyFlagged = driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
                            driveId,
                            student.getId(),
                            "DOWNSTREAM_DISCREPANCY",
                            DriveReviewWorkItem.STATUS_REQUIRES_REVIEW
                        );
                        if (!alreadyFlagged) {
                            DriveReviewWorkItem reviewItem = new DriveReviewWorkItem(
                                drive,
                                round,
                                subRound,
                                student,
                                app,
                                "DOWNSTREAM_DISCREPANCY",
                                "Candidate rejected in Round " + round.getRoundSequence() + " (" + round.getName() +
                                ") but already has recorded result in downstream Round " + subRound.getRoundSequence() +
                                " (" + subRound.getName() + "). Requires TPO resolution."
                            );
                            driveReviewWorkItemRepository.save(reviewItem);
                        }
                    }
                }

                // Recalculate application status to REJECTED if currently SHORTLISTED or IN_PROCESS
                String oldAppStatus = app.getStatus();
                if (!"REJECTED".equals(oldAppStatus)) {
                    app.setStatus("REJECTED");
                    driveApplicationRepository.save(app);

                    DriveApplicationAuditLog appAudit = new DriveApplicationAuditLog();
                    appAudit.setApplication(app);
                    appAudit.setActor(tpo);
                    appAudit.setEventType("STATUS_CHANGE");
                    appAudit.setFromStatus(oldAppStatus);
                    appAudit.setToStatus("REJECTED");
                    appAudit.setReason("Result corrected to " + newStatus + " in Round " + round.getRoundSequence() + ": " + rawReason);
                    driveApplicationAuditLogRepository.save(appAudit);
                }
            } else if ("QUALIFIED".equals(newStatus)) {
                // If candidate corrected to QUALIFIED:
                String oldAppStatus = app.getStatus();
                long totalRoundsInDrive = driveRoundRepository.countByDrive_Id(driveId);
                boolean isLastRound = round.getRoundSequence() >= totalRoundsInDrive;
                String targetAppStatus = isLastRound ? "SELECTED" : "SHORTLISTED";

                if (!targetAppStatus.equals(oldAppStatus) && !"WITHDRAWN".equals(oldAppStatus)) {
                    app.setStatus(targetAppStatus);
                    driveApplicationRepository.save(app);

                    DriveApplicationAuditLog appAudit = new DriveApplicationAuditLog();
                    appAudit.setApplication(app);
                    appAudit.setActor(tpo);
                    appAudit.setEventType("STATUS_CHANGE");
                    appAudit.setFromStatus(oldAppStatus);
                    appAudit.setToStatus(targetAppStatus);
                    appAudit.setReason("Result corrected to QUALIFIED in Round " + round.getRoundSequence() + ": " + rawReason);
                    driveApplicationAuditLogRepository.save(appAudit);
                }
            }
        }

        // 5. Post-commit notification ONLY for the affected student
        if (student.getEmail() != null) {
            String studentEmail = student.getEmail();
            String payload = "{\"to\":\"" + studentEmail +
                "\",\"subject\":\"Result Correction: Round " + round.getRoundSequence() + " (" + round.getName() + ")\"" +
                ",\"body\":\"Your result for round '" + round.getName() + "' has been updated from " + oldStatus +
                " to " + newStatus + ". Reason: " + rawReason + "\"}";
            jobQueueService.enqueueAfterCommit("EMAIL", payload, Instant.now());
        }

        // 6. Map to response
        StudentProfile profile = studentProfileRepository.findByUser_Id(student.getId()).orElse(null);
        String studentName = profile != null && profile.getFullName() != null ? profile.getFullName() : student.getEmail();
        String studentRoll = profile != null ? profile.getRollNumber() : null;

        return new ResultCorrectionResponse(
            correction.getId(),
            result.getId(),
            round.getId(),
            round.getRoundSequence(),
            round.getName(),
            student.getId(),
            studentName,
            student.getEmail(),
            studentRoll,
            correction.getVersionNumber(),
            oldStatus,
            newStatus,
            oldScore,
            newScore,
            rawReason,
            tpo.getEmail(),
            correction.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<ResultCorrectionResponse> getCorrectionsForResult(Long driveId, Long roundId, Long resultId) {
        verifyDriveExists(driveId);
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        DriveRoundResult result = driveRoundResultRepository.findById(resultId)
            .orElseThrow(() -> new IllegalArgumentException("Result not found with id: " + resultId));

        if (!result.getRound().getId().equals(roundId)) {
            throw new IllegalArgumentException("Result " + resultId + " does not belong to round " + roundId);
        }

        if (driveRoundResultCorrectionRepository == null) {
            return List.of();
        }

        List<DriveRoundResultCorrection> corrections =
            driveRoundResultCorrectionRepository.findByResult_IdOrderByVersionNumberAsc(resultId);

        StudentProfile profile = studentProfileRepository.findByUser_Id(result.getStudent().getId()).orElse(null);
        String studentName = profile != null && profile.getFullName() != null ? profile.getFullName() : result.getStudent().getEmail();
        String studentRoll = profile != null ? profile.getRollNumber() : null;

        return corrections.stream()
            .map(c -> new ResultCorrectionResponse(
                c.getId(),
                result.getId(),
                round.getId(),
                round.getRoundSequence(),
                round.getName(),
                result.getStudent().getId(),
                studentName,
                result.getStudent().getEmail(),
                studentRoll,
                c.getVersionNumber(),
                c.getOldStatus(),
                c.getNewStatus(),
                c.getOldScore(),
                c.getNewScore(),
                c.getReason(),
                c.getRequestedBy() != null ? c.getRequestedBy().getEmail() : "system",
                c.getCreatedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewWorkItemResponse> getReviewWorkQueue(Long driveId) {
        verifyDriveExists(driveId);
        if (driveReviewWorkItemRepository == null) {
            return List.of();
        }
        List<DriveReviewWorkItem> items = driveReviewWorkItemRepository.findByDrive_IdOrderByCreatedAtDesc(driveId);
        return items.stream().map(this::mapToReviewItemResponse).toList();
    }

    public ReviewWorkItemResponse resolveReviewItem(Long itemId, ResolveReviewItemRequest request, String tpoEmail) {
        if (driveReviewWorkItemRepository == null) {
            throw new IllegalStateException("Review work item repository is not configured");
        }

        DriveReviewWorkItem item = driveReviewWorkItemRepository.findById(itemId)
            .orElseThrow(() -> new IllegalArgumentException("Review item not found: " + itemId));

        User tpo = userRepository.findByEmail(tpoEmail)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found"));

        String rawAction = request.resolution() != null ? request.resolution().trim().toUpperCase() : "RESOLVED";
        if (!DriveReviewWorkItem.STATUS_RESOLVED.equals(rawAction) && !DriveReviewWorkItem.STATUS_DISMISSED.equals(rawAction)) {
            rawAction = DriveReviewWorkItem.STATUS_RESOLVED;
        }

        item.setStatus(rawAction);
        item.setResolvedBy(tpo);
        item.setResolutionNotes(request.notes() != null ? request.notes().trim() : "Resolved by TPO");
        item.setResolvedAt(LocalDateTime.now());

        DriveReviewWorkItem saved = driveReviewWorkItemRepository.save(item);
        return mapToReviewItemResponse(saved);
    }

    private ReviewWorkItemResponse mapToReviewItemResponse(DriveReviewWorkItem item) {
        User student = item.getStudent();
        StudentProfile profile = studentProfileRepository.findByUser_Id(student.getId()).orElse(null);
        String studentName = profile != null && profile.getFullName() != null ? profile.getFullName() : student.getEmail();
        String studentRoll = profile != null ? profile.getRollNumber() : null;

        return new ReviewWorkItemResponse(
            item.getId(),
            item.getDrive().getId(),
            item.getDrive().getTitle(),
            item.getDrive().getCompany() != null ? item.getDrive().getCompany().getName() : "Company",
            item.getRound() != null ? item.getRound().getId() : null,
            item.getRound() != null ? item.getRound().getRoundSequence() : null,
            item.getRound() != null ? item.getRound().getName() : null,
            item.getDownstreamRound() != null ? item.getDownstreamRound().getId() : null,
            item.getDownstreamRound() != null ? item.getDownstreamRound().getRoundSequence() : null,
            item.getDownstreamRound() != null ? item.getDownstreamRound().getName() : null,
            student.getId(),
            studentName,
            student.getEmail(),
            studentRoll,
            item.getApplication() != null ? item.getApplication().getId() : null,
            item.getIssueType(),
            item.getReason(),
            item.getStatus(),
            item.getResolutionNotes(),
            item.getResolvedBy() != null ? item.getResolvedBy().getEmail() : null,
            item.getResolvedAt(),
            item.getCreatedAt()
        );
    }

    private void verifyDriveExists(Long driveId) {
        if (!driveDraftRepository.existsById(driveId)) {
            throw new IllegalArgumentException("Drive not found: " + driveId);
        }
    }
}
