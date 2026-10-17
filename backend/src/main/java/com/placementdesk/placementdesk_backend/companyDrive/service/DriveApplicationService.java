package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DriveApplicationService {

    private final DriveEligibilityService driveEligibilityService;
    private final DriveApplicationRepository applicationRepository;
    private final DriveDraftRepository driveDraftRepository;
    private final UserRepository userRepository;
    private final StudentResumeService studentResumeService;

    public DriveApplicationService(
        DriveEligibilityService driveEligibilityService,
        DriveApplicationRepository applicationRepository,
        DriveDraftRepository driveDraftRepository,
        UserRepository userRepository,
        StudentResumeService studentResumeService
    ) {
        this.driveEligibilityService = driveEligibilityService;
        this.applicationRepository = applicationRepository;
        this.driveDraftRepository = driveDraftRepository;
        this.userRepository = userRepository;
        this.studentResumeService = studentResumeService;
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

        DriveApplication saved = applicationRepository.save(application);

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
}
