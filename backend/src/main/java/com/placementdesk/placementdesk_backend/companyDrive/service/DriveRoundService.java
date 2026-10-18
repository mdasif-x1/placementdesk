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
                currentResult != null ? currentResult.getRemarks() : null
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

    private void verifyDriveExists(Long driveId) {
        if (!driveDraftRepository.existsById(driveId)) {
            throw new IllegalArgumentException("Drive not found: " + driveId);
        }
    }
}
