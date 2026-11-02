package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.dto.VerifiedAcademicEligibilityResponse;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityReasonCode;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
public class DriveEligibilityService {

    private final AcademicVerificationService academicVerificationService;
    private final StudentProfileService studentProfileService;
    private final StudentResumeService studentResumeService;
    private final DriveDraftRepository driveDraftRepository;
    private final DriveCriteriaSnapshotRepository criteriaSnapshotRepository;
    private final UserRepository userRepository;

    @Autowired
    public DriveEligibilityService(
        AcademicVerificationService academicVerificationService,
        StudentProfileService studentProfileService,
        StudentResumeService studentResumeService,
        DriveDraftRepository driveDraftRepository,
        DriveCriteriaSnapshotRepository criteriaSnapshotRepository,
        UserRepository userRepository
    ) {
        this.academicVerificationService = academicVerificationService;
        this.studentProfileService = studentProfileService;
        this.studentResumeService = studentResumeService;
        this.driveDraftRepository = driveDraftRepository;
        this.criteriaSnapshotRepository = criteriaSnapshotRepository;
        this.userRepository = userRepository;
    }

    public DriveEligibilityService(
        AcademicVerificationService academicVerificationService,
        StudentProfileService studentProfileService,
        StudentResumeService studentResumeService,
        DriveDraftRepository driveDraftRepository,
        DriveCriteriaSnapshotRepository criteriaSnapshotRepository
    ) {
        this(
            academicVerificationService,
            studentProfileService,
            studentResumeService,
            driveDraftRepository,
            criteriaSnapshotRepository,
            null
        );
    }

    @Transactional(readOnly = true)
    public DriveEligibilityResponse evaluate(
        Long driveId,
        String studentEmail
    ) {
        if (driveId == null) {
            throw new IllegalArgumentException("Drive ID is required");
        }

        if (studentEmail == null || studentEmail.isBlank()) {
            throw new IllegalArgumentException("Student email is required");
        }

        DriveDraft drive = driveDraftRepository.findById(driveId)
            .orElseThrow(() ->
                new IllegalArgumentException("Drive not found")
            );

        List<String> reasons = new ArrayList<>();

        DriveCriteriaSnapshot snapshot = criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(driveId)
            .orElse(null);

        Integer criteriaVersion = snapshot == null
            ? null
            : snapshot.getCriteriaVersion();

        Long academicVersion = null;

        String status = drive.getStatus();

        if (!"PUBLISHED".equals(status)
            && !"IN_PROGRESS".equals(status)) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.DRIVE_NOT_OPEN
            );
        }

        if (snapshot == null) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.DRIVE_NOT_OPEN
            );
        }

        LocalDateTime deadline = snapshot != null
            ? snapshot.getApplicationDeadline()
            : drive.getApplicationDeadline();

        if (deadline != null
            && !deadline.isAfter(LocalDateTime.now())) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.DEADLINE_PASSED
            );
        }

        if (userRepository != null) {
            User student = userRepository.findByEmail(studentEmail).orElse(null);
            if (student != null && !AccountState.APPROVED.equals(student.getAccountState())) {
                addReason(
                    reasons,
                    DriveEligibilityReasonCode.ACCOUNT_PENDING_APPROVAL
                );
            }
        }

        ProfileResponse profile = null;

        try {
            profile = studentProfileService
                .getProfileByStudentEmail(studentEmail);

            if (!studentProfileService.isProfileComplete(studentEmail)) {
                addReason(
                    reasons,
                    DriveEligibilityReasonCode.PROFILE_INCOMPLETE
                );
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.PROFILE_INCOMPLETE
            );
        }

        try {
            studentResumeService
                .requireActiveResumeVersionIdForApplication(studentEmail);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.PROFILE_INCOMPLETE
            );
        }

        VerifiedAcademicEligibilityResponse academic = null;

        try {
            academic = academicVerificationService
                .requireVerifiedAcademicForEligibility(studentEmail);

            academicVersion = academic.submissionVersion();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.ACADEMICS_UNVERIFIED
            );
        }

        if (snapshot != null && academic != null) {
            checkAcademicEligibility(snapshot, academic, reasons);
        }

        if (snapshot != null && profile != null) {
            checkBranchEligibility(snapshot, profile, reasons);
            checkBatchEligibility(snapshot, profile, reasons);
        }

        return new DriveEligibilityResponse(
            driveId,
            reasons.isEmpty(),
            List.copyOf(reasons),
            criteriaVersion,
            academicVersion
        );
    }

    private void checkAcademicEligibility(
        DriveCriteriaSnapshot snapshot,
        VerifiedAcademicEligibilityResponse academic,
        List<String> reasons
    ) {
        if (snapshot.getMinimumCgpa() != null
            && (academic.cgpa() == null
            || academic.cgpa().compareTo(
            snapshot.getMinimumCgpa()
        ) < 0)) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.CGPA_LOW
            );
        }

        if (snapshot.getMaximumBacklogs() != null
            && (academic.backlogCount() == null
            || academic.backlogCount()
            > snapshot.getMaximumBacklogs())) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.BACKLOG_LIMIT
            );
        }
    }

    private void checkBranchEligibility(
        DriveCriteriaSnapshot snapshot,
        ProfileResponse profile,
        List<String> reasons
    ) {
        String allowedBranches = snapshot.getEligibleBranches();

        if (allowedBranches == null || allowedBranches.isBlank()) {
            return;
        }

        List<String> branches = Arrays.stream(
                allowedBranches
                    .replace("[", "")
                    .replace("]", "")
                    .replace("\"", "")
                    .split("[,\\r\\n]+")
            )
            .map(String::trim)
            .filter(value -> !value.isEmpty())
            .map(value -> value.toLowerCase(Locale.ROOT))
            .toList();

        String studentBranch = profile.branch() == null
            ? ""
            : profile.branch().trim().toLowerCase(Locale.ROOT);

        if (!branches.isEmpty() && !branches.contains(studentBranch)) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.BRANCH_NOT_ALLOWED
            );
        }
    }

    private void checkBatchEligibility(
        DriveCriteriaSnapshot snapshot,
        ProfileResponse profile,
        List<String> reasons
    ) {
        String eligibleBatch = snapshot.getEligibleBatch();
        String studentBatch = profile.batch();

        if (eligibleBatch == null || eligibleBatch.isBlank()) {
            return;
        }

        if (studentBatch == null
            || !eligibleBatch.trim().equalsIgnoreCase(studentBatch.trim())) {
            addReason(
                reasons,
                DriveEligibilityReasonCode.BATCH_NOT_ALLOWED
            );
        }
    }

    private void addReason(
        List<String> reasons,
        DriveEligibilityReasonCode reasonCode
    ) {
        String code = reasonCode.name();

        if (!reasons.contains(code)) {
            reasons.add(code);
        }
    }
}
