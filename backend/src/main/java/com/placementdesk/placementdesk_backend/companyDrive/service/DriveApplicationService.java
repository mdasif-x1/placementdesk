package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentApplicationSummaryResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentRoundTimelineItem;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DriveApplicationService {

    private final DriveEligibilityService driveEligibilityService;
    private final DriveApplicationRepository applicationRepository;
    private final DriveDraftRepository driveDraftRepository;
    private final DriveCriteriaSnapshotRepository snapshotRepository;
    private final UserRepository userRepository;
    private final StudentResumeService studentResumeService;
    private final DriveApplicationAuditLogRepository auditLogRepository;
    private final DriveRoundRepository driveRoundRepository;
    private final DriveRoundResultRepository driveRoundResultRepository;

    @Autowired
    public DriveApplicationService(
        DriveEligibilityService driveEligibilityService,
        DriveApplicationRepository applicationRepository,
        DriveDraftRepository driveDraftRepository,
        DriveCriteriaSnapshotRepository snapshotRepository,
        UserRepository userRepository,
        StudentResumeService studentResumeService,
        DriveApplicationAuditLogRepository auditLogRepository,
        DriveRoundRepository driveRoundRepository,
        DriveRoundResultRepository driveRoundResultRepository
    ) {
        this.driveEligibilityService = driveEligibilityService;
        this.applicationRepository = applicationRepository;
        this.driveDraftRepository = driveDraftRepository;
        this.snapshotRepository = snapshotRepository;
        this.userRepository = userRepository;
        this.studentResumeService = studentResumeService;
        this.auditLogRepository = auditLogRepository;
        this.driveRoundRepository = driveRoundRepository;
        this.driveRoundResultRepository = driveRoundResultRepository;
    }

    public DriveApplicationService(
        DriveEligibilityService driveEligibilityService,
        DriveApplicationRepository applicationRepository,
        DriveDraftRepository driveDraftRepository,
        DriveCriteriaSnapshotRepository snapshotRepository,
        UserRepository userRepository,
        StudentResumeService studentResumeService,
        DriveApplicationAuditLogRepository auditLogRepository
    ) {
        this(
            driveEligibilityService,
            applicationRepository,
            driveDraftRepository,
            snapshotRepository,
            userRepository,
            studentResumeService,
            auditLogRepository,
            null,
            null
        );
    }


    @Transactional
    public DriveApplicationResponse apply(
        Long driveId,
        String studentEmail
    ) {
        if (driveId == null) {
            throw new IllegalArgumentException("Drive ID is required");
        }

        if (studentEmail == null || studentEmail.isBlank()) {
            throw new IllegalArgumentException("Student email is required");
        }

        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() ->
                new IllegalArgumentException("Student account not found")
            );

        if (!AccountState.APPROVED.equals(student.getAccountState())) {
            throw new IllegalStateException(
                "Your account is pending placement office approval. You cannot apply to drives yet."
            );
        }

        DriveEligibilityResponse eligibility =
            driveEligibilityService.evaluate(driveId, studentEmail);

        if (!eligibility.eligible()) {
            throw new IllegalStateException(
                "You are not eligible to apply. Reason codes: "
                    + String.join(", ", eligibility.reasonCodes())
            );
        }

        if (eligibility.criteriaVersion() == null
            || eligibility.criteriaVersion() < 1
            || eligibility.academicVersion() == null
            || eligibility.academicVersion() < 1) {
            throw new IllegalStateException(
                "Eligibility version information is missing"
            );
        }

        if (applicationRepository.existsByDrive_IdAndStudent_Id(
            driveId,
            student.getId()
        )) {
            throw new IllegalStateException(
                "You have already applied to this drive"
            );
        }

        DriveDraft drive = driveDraftRepository.findById(driveId)
            .orElseThrow(() ->
                new IllegalArgumentException("Drive not found")
            );

        Long resumeVersionId = studentResumeService
            .requireActiveResumeVersionIdForApplication(studentEmail);

        DriveApplication application = new DriveApplication();
        application.setDrive(drive);
        application.setStudent(student);
        application.setCriteriaVersion(eligibility.criteriaVersion());
        application.setAcademicVersion(eligibility.academicVersion());
        application.setResumeVersionId(resumeVersionId);
        application.setStatus("SUBMITTED");

        DriveApplication saved;
        try {
            saved = applicationRepository.save(application);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new IllegalStateException("You have already applied to this drive", ex);
        }

        DriveApplicationAuditLog auditLog = new DriveApplicationAuditLog();
        auditLog.setApplication(saved);
        auditLog.setActor(student);
        auditLog.setEventType("APPLIED");
        auditLog.setFromStatus(null);
        auditLog.setToStatus(saved.getStatus());
        auditLog.setReason("Application submitted");
        auditLogRepository.save(auditLog);

        return new DriveApplicationResponse(
            saved.getId(),
            drive.getId(),
            saved.getStatus(),
            saved.getAppliedAt(),
            saved.getCriteriaVersion(),
            saved.getAcademicVersion(),
            saved.getResumeVersionId()
        );
    }

    @Transactional
    public DriveApplicationResponse withdraw(
        Long applicationId,
        String studentEmail,
        String reason
    ) {
        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID is required");
        }

        if (studentEmail == null || studentEmail.isBlank()) {
            throw new IllegalArgumentException("Student email is required");
        }

        String sanitizedReason = (reason != null && !reason.isBlank()) ? reason.trim() : null;
        if (sanitizedReason != null && sanitizedReason.length() > 500) {
            throw new IllegalArgumentException("Withdrawal reason must not exceed 500 characters");
        }

        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() ->
                new IllegalArgumentException("Student account not found")
            );

        DriveApplication application = applicationRepository.findById(applicationId)
            .orElseThrow(() ->
                new IllegalArgumentException("Application not found")
            );

        if (!application.getStudent().getId().equals(student.getId())) {
            throw new IllegalArgumentException("Application not found");
        }

        if (!"SUBMITTED".equals(application.getStatus())) {
            throw new IllegalStateException(
                "Application cannot be withdrawn in its current status: " + application.getStatus()
            );
        }

        DriveDraft drive = application.getDrive();
        if (!"PUBLISHED".equals(drive.getStatus()) && !"IN_PROGRESS".equals(drive.getStatus())) {
            throw new IllegalStateException(
                "Withdrawal is not allowed when drive status is " + drive.getStatus()
            );
        }

        DriveCriteriaSnapshot snapshot = snapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(drive.getId())
            .orElse(null);

        if (snapshot != null && snapshot.getApplicationDeadline() != null) {
            if (LocalDateTime.now().isAfter(snapshot.getApplicationDeadline())) {
                throw new IllegalStateException(
                    "Withdrawal deadline has passed for this drive"
                );
            }
        }

        String oldStatus = application.getStatus();
        application.setStatus("WITHDRAWN");
        application.setWithdrawalReason(sanitizedReason);
        application.setWithdrawnAt(LocalDateTime.now());

        DriveApplication saved = applicationRepository.save(application);

        DriveApplicationAuditLog auditLog = new DriveApplicationAuditLog();
        auditLog.setApplication(saved);
        auditLog.setActor(student);
        auditLog.setEventType("WITHDRAWN");
        auditLog.setFromStatus(oldStatus);
        auditLog.setToStatus("WITHDRAWN");
        auditLog.setReason(sanitizedReason);
        auditLogRepository.save(auditLog);

        return new DriveApplicationResponse(
            saved.getId(),
            drive.getId(),
            saved.getStatus(),
            saved.getAppliedAt(),
            saved.getCriteriaVersion(),
            saved.getAcademicVersion(),
            saved.getResumeVersionId()
        );
    }

    @Transactional(readOnly = true)
    public List<StudentApplicationSummaryResponse> getStudentApplications(String studentEmail) {
        if (studentEmail == null || studentEmail.isBlank()) {
            throw new IllegalArgumentException("Student email is required");
        }

        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() ->
                new IllegalArgumentException("Student account not found")
            );

        List<DriveApplication> applications = applicationRepository
            .findByStudent_IdOrderByAppliedAtDesc(student.getId());

        return mapApplicationsToSummaries(applications);
    }

    @Transactional(readOnly = true)
    public List<StudentApplicationSummaryResponse> getStudentApplications(String studentEmail, int page, int size) {
        if (studentEmail == null || studentEmail.isBlank()) {
            throw new IllegalArgumentException("Student email is required");
        }

        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() ->
                new IllegalArgumentException("Student account not found")
            );

        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);

        List<DriveApplication> applications = applicationRepository
            .findByStudent_IdOrderByAppliedAtDesc(student.getId(), pageable);

        return mapApplicationsToSummaries(applications);
    }

    private List<StudentApplicationSummaryResponse> mapApplicationsToSummaries(List<DriveApplication> applications) {
        LocalDateTime now = LocalDateTime.now();

        return applications.stream().map(app -> {
            DriveDraft drive = app.getDrive();
            DriveCriteriaSnapshot snapshot = snapshotRepository
                .findTopByDrive_IdOrderByCriteriaVersionDesc(drive.getId())
                .orElse(null);
            LocalDateTime deadline = snapshot == null ? null : snapshot.getApplicationDeadline();

            boolean canWithdraw = "SUBMITTED".equals(app.getStatus())
                && ("PUBLISHED".equals(drive.getStatus()) || "IN_PROGRESS".equals(drive.getStatus()))
                && (deadline == null || now.isBefore(deadline));

            return new StudentApplicationSummaryResponse(
                app.getId(),
                drive.getId(),
                drive.getCompany() != null ? drive.getCompany().getName() : null,
                drive.getTitle(),
                drive.getRole(),
                drive.getLocation(),
                drive.getStatus(),
                deadline,
                app.getStatus(),
                app.getAppliedAt(),
                app.getWithdrawnAt(),
                app.getWithdrawalReason(),
                app.getCriteriaVersion(),
                app.getAcademicVersion(),
                app.getResumeVersionId(),
                canWithdraw
            );
        }).toList();
    }

    @Transactional(readOnly = true)
    public DriveApplicationTimelineResponse getStudentApplicationTimeline(
        Long applicationId,
        String studentEmail
    ) {
        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID is required");
        }

        if (studentEmail == null || studentEmail.isBlank()) {
            throw new IllegalArgumentException("Student email is required");
        }

        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() ->
                new IllegalArgumentException("Student account not found")
            );

        DriveApplication application = applicationRepository.findById(applicationId)
            .orElseThrow(() ->
                new IllegalArgumentException("Application not found")
            );

        if (!application.getStudent().getId().equals(student.getId())) {
            throw new IllegalArgumentException("Application not found");
        }

        return buildTimelineResponse(application, student);
    }

    @Transactional(readOnly = true)
    public DriveApplicationTimelineResponse getTpoApplicationTimeline(Long applicationId) {
        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID is required");
        }

        DriveApplication application = applicationRepository.findById(applicationId)
            .orElseThrow(() ->
                new IllegalArgumentException("Application not found")
            );

        return buildTimelineResponse(application, application.getStudent());
    }

    private DriveApplicationTimelineResponse buildTimelineResponse(DriveApplication application, User student) {
        List<DriveApplicationAuditLog> logs = auditLogRepository
            .findByApplication_IdOrderByCreatedAtAsc(application.getId());

        List<DriveApplicationTimelineResponse.TimelineEvent> events = logs.stream()
            .map(log -> new DriveApplicationTimelineResponse.TimelineEvent(
                log.getId(),
                log.getEventType(),
                log.getFromStatus(),
                log.getToStatus(),
                log.getActor() != null && log.getActor().getRole() != null ? log.getActor().getRole().getName() : "UNKNOWN",
                log.getActor() != null ? log.getActor().getEmail() : "system",
                log.getReason(),
                log.getCreatedAt()
            ))
            .toList();

        DriveDraft drive = application.getDrive();
        List<StudentRoundTimelineItem> rounds = buildStudentRoundTimeline(application, student);

        return new DriveApplicationTimelineResponse(
            application.getId(),
            drive.getId(),
            drive.getCompany() != null ? drive.getCompany().getName() : null,
            drive.getTitle(),
            drive.getRole(),
            drive.getLocation(),
            application.getStatus(),
            application.getAppliedAt(),
            application.getWithdrawnAt(),
            application.getWithdrawalReason(),
            application.getCriteriaVersion(),
            application.getAcademicVersion(),
            application.getResumeVersionId(),
            rounds,
            events
        );
    }

    private List<StudentRoundTimelineItem> buildStudentRoundTimeline(
        DriveApplication application,
        User student
    ) {
        if (driveRoundRepository == null || driveRoundResultRepository == null || student == null) {
            return List.of();
        }

        DriveDraft drive = application.getDrive();
        List<DriveRound> rounds = driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(drive.getId());
        if (rounds.isEmpty()) {
            return List.of();
        }

        boolean appIsWithdrawn = "WITHDRAWN".equals(application.getStatus());
        List<StudentRoundTimelineItem> timelineItems = new ArrayList<>();
        int totalRounds = rounds.size();

        for (int i = 0; i < totalRounds; i++) {
            DriveRound round = rounds.get(i);
            boolean isLastRound = (i == totalRounds - 1);
            Optional<DriveRoundResult> resultOpt = driveRoundResultRepository
                .findByRound_IdAndStudent_Id(round.getId(), student.getId());

            if (!round.isResultsPublished()) {
                // Security rule: Draft results / scores MUST NEVER leak to students before official publication
                timelineItems.add(new StudentRoundTimelineItem(
                    round.getId(),
                    round.getRoundSequence(),
                    round.getName(),
                    round.getRoundType(),
                    round.getDescription(),
                    round.getStatus(),
                    false,
                    null,
                    "PENDING",
                    null,
                    "Result pending",
                    appIsWithdrawn ? "Application withdrawn by candidate." : "Round evaluations are in progress. Official results will be published once finalized."
                ));
                continue;
            }

            // Results ARE published for this round
            if (resultOpt.isEmpty()) {
                // Student has no recorded evaluation in this published round (eliminated earlier or not eligible)
                break;
            }

            DriveRoundResult result = resultOpt.get();
            String status = result.getStatus(); // QUALIFIED, REJECTED, ON_HOLD, ATTENDED, ABSENT, PENDING
            String displayCopy;
            String nextStepAdvice;
            boolean isTerminalFailure = false;

            if ("QUALIFIED".equals(status)) {
                displayCopy = "Qualified for next round";
                if (isLastRound) {
                    nextStepAdvice = "Congratulations! You have qualified all rounds for this placement drive.";
                } else {
                    DriveRound nextRound = rounds.get(i + 1);
                    nextStepAdvice = "You have advanced to Round " + nextRound.getRoundSequence() + " (" + nextRound.getName() + "). Prepare for the upcoming schedule.";
                }
            } else if ("REJECTED".equals(status)) {
                displayCopy = "Not selected";
                nextStepAdvice = "Thank you for participating. Your placement drive journey concludes at this stage.";
                isTerminalFailure = true;
            } else if ("ABSENT".equals(status)) {
                displayCopy = "Not selected";
                nextStepAdvice = "Marked absent for this round. No further rounds scheduled.";
                isTerminalFailure = true;
            } else if ("ON_HOLD".equals(status)) {
                displayCopy = "Result pending";
                nextStepAdvice = "Your round evaluation is on hold. The placement team will update your status soon.";
            } else if ("ATTENDED".equals(status)) {
                displayCopy = "Result pending";
                nextStepAdvice = "Attendance verified. Evaluation is underway.";
            } else {
                displayCopy = "Result pending";
                nextStepAdvice = "Results are being finalized by the recruitment panel.";
            }

            // Security rule: remarks (private TPO notes) is NEVER passed into StudentRoundTimelineItem
            boolean isCorrected = result.isCorrected();
            String correctionSummary = isCorrected ? "Result status was updated based on an official review." : null;

            timelineItems.add(new StudentRoundTimelineItem(
                round.getId(),
                round.getRoundSequence(),
                round.getName(),
                round.getRoundType(),
                round.getDescription(),
                round.getStatus(),
                true,
                round.getPublishedAt(),
                status,
                result.getScore(),
                displayCopy,
                nextStepAdvice,
                isCorrected,
                correctionSummary
            ));

            // Mandatory security rule: Rejected candidates must NEVER see later-round schedules or details
            if (isTerminalFailure) {
                break;
            }
        }

        return timelineItems;
    }
}
