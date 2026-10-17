package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ApplicantReviewResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.io.IOException;
import java.io.Writer;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TpoApplicantManagementService {

    private static final DateTimeFormatter DATE_FORMATTER =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String[] CSV_HEADERS = {
        "Application ID",
        "Drive ID",
        "Company Name",
        "Drive Title",
        "Student Name",
        "Roll Number",
        "Student Email",
        "Branch",
        "Batch",
        "CGPA",
        "Active Backlogs",
        "Application Status",
        "Applied At",
        "Withdrawn At",
        "Withdrawal Reason",
        "Criteria Version",
        "Academic Version",
        "Resume Version ID"
    };

    private static final Set<String> ALLOWED_STATUSES = Set.of(
        "SUBMITTED",
        "UNDER_REVIEW",
        "IN_PROCESS",
        "SHORTLISTED",
        "SELECTED",
        "REJECTED",
        "WITHDRAWN"
    );

    private final DriveApplicationRepository applicationRepository;
    private final DriveDraftRepository driveDraftRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final AcademicRecordRepository academicRecordRepository;

    public TpoApplicantManagementService(
        DriveApplicationRepository applicationRepository,
        DriveDraftRepository driveDraftRepository,
        StudentProfileRepository studentProfileRepository,
        AcademicRecordRepository academicRecordRepository
    ) {
        this.applicationRepository = applicationRepository;
        this.driveDraftRepository = driveDraftRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.academicRecordRepository = academicRecordRepository;
    }

    @Transactional(readOnly = true)
    public Page<ApplicantReviewResponse> findApplicants(
        Long driveId,
        String branch,
        String status,
        String search,
        int page,
        int size
    ) {
        if (driveId == null) {
            throw new IllegalArgumentException("Drive ID is required");
        }

        if (page < 0) {
            throw new IllegalArgumentException("Page number cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }

        DriveDraft drive = driveDraftRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found"));

        String normalizedStatus = normalizeFilter(status);
        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase();
            if (!ALLOWED_STATUSES.contains(normalizedStatus)) {
                throw new IllegalArgumentException("Unsupported application status: " + status);
            }
        }

        String normalizedBranch = normalizeFilter(branch);
        String normalizedSearch = normalizeFilter(search);

        Pageable pageable = PageRequest.of(page, size);
        Page<DriveApplication> applications = applicationRepository.findDriveApplicants(
            driveId,
            normalizedStatus,
            normalizedBranch,
            normalizedSearch,
            pageable
        );

        List<Long> studentUserIds = applications.getContent().stream()
            .map(app -> app.getStudent().getId())
            .distinct()
            .toList();

        Map<Long, StudentProfile> profileMap = fetchProfileMap(studentUserIds);
        Map<Long, AcademicRecord> academicMap = fetchAcademicMap(studentUserIds);

        return applications.map(app -> toResponse(app, drive, profileMap, academicMap));
    }

    @Transactional(readOnly = true)
    public void exportApplicantsCsv(
        Long driveId,
        String branch,
        String status,
        String search,
        Writer writer
    ) throws IOException {
        if (driveId == null) {
            throw new IllegalArgumentException("Drive ID is required");
        }

        DriveDraft drive = driveDraftRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException("Drive not found"));

        String normalizedStatus = normalizeFilter(status);
        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase();
            if (!ALLOWED_STATUSES.contains(normalizedStatus)) {
                throw new IllegalArgumentException("Unsupported application status: " + status);
            }
        }

        String normalizedBranch = normalizeFilter(branch);
        String normalizedSearch = normalizeFilter(search);

        List<DriveApplication> applications = applicationRepository.findAllDriveApplicants(
            driveId,
            normalizedStatus,
            normalizedBranch,
            normalizedSearch
        );

        List<Long> studentUserIds = applications.stream()
            .map(app -> app.getStudent().getId())
            .distinct()
            .toList();

        Map<Long, StudentProfile> profileMap = fetchProfileMap(studentUserIds);
        Map<Long, AcademicRecord> academicMap = fetchAcademicMap(studentUserIds);

        CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
            .setHeader(CSV_HEADERS)
            .build();

        try (CSVPrinter printer = new CSVPrinter(writer, csvFormat)) {
            for (DriveApplication app : applications) {
                Long studentId = app.getStudent().getId();
                StudentProfile profile = profileMap.get(studentId);
                AcademicRecord academic = academicMap.get(studentId);

                printer.printRecord(
                    app.getId(),
                    drive.getId(),
                    CsvFormulaSanitizer.sanitize(drive.getCompany() != null ? drive.getCompany().getName() : ""),
                    CsvFormulaSanitizer.sanitize(drive.getTitle()),
                    CsvFormulaSanitizer.sanitize(profile != null ? profile.getFullName() : ""),
                    CsvFormulaSanitizer.sanitize(profile != null ? profile.getRollNumber() : ""),
                    CsvFormulaSanitizer.sanitize(app.getStudent().getEmail()),
                    CsvFormulaSanitizer.sanitize(profile != null ? profile.getBranch() : ""),
                    CsvFormulaSanitizer.sanitize(profile != null ? profile.getBatch() : ""),
                    academic != null && academic.getCgpa() != null ? academic.getCgpa().toPlainString() : "",
                    academic != null && academic.getBacklogCount() != null ? String.valueOf(academic.getBacklogCount()) : "",
                    CsvFormulaSanitizer.sanitize(app.getStatus()),
                    app.getAppliedAt() != null ? app.getAppliedAt().format(DATE_FORMATTER) : "",
                    app.getWithdrawnAt() != null ? app.getWithdrawnAt().format(DATE_FORMATTER) : "",
                    CsvFormulaSanitizer.sanitize(app.getWithdrawalReason() != null ? app.getWithdrawalReason() : ""),
                    app.getCriteriaVersion(),
                    app.getAcademicVersion(),
                    app.getResumeVersionId() != null ? app.getResumeVersionId() : ""
                );
            }
            printer.flush();
        }
    }

    private Map<Long, StudentProfile> fetchProfileMap(List<Long> studentUserIds) {
        if (studentUserIds.isEmpty()) {
            return Map.of();
        }
        return studentProfileRepository.findByUser_IdIn(studentUserIds).stream()
            .collect(Collectors.toMap(
                sp -> sp.getUser().getId(),
                Function.identity(),
                (existing, replacement) -> existing
            ));
    }

    private Map<Long, AcademicRecord> fetchAcademicMap(List<Long> studentUserIds) {
        if (studentUserIds.isEmpty()) {
            return Map.of();
        }
        return academicRecordRepository.findByStudentProfile_User_IdIn(studentUserIds).stream()
            .collect(Collectors.toMap(
                ar -> ar.getStudentProfile().getUser().getId(),
                Function.identity(),
                (existing, replacement) -> existing
            ));
    }

    private ApplicantReviewResponse toResponse(
        DriveApplication app,
        DriveDraft drive,
        Map<Long, StudentProfile> profileMap,
        Map<Long, AcademicRecord> academicMap
    ) {
        Long studentId = app.getStudent().getId();
        StudentProfile profile = profileMap.get(studentId);
        AcademicRecord academic = academicMap.get(studentId);

        return new ApplicantReviewResponse(
            app.getId(),
            drive.getId(),
            drive.getCompany() != null ? drive.getCompany().getName() : null,
            drive.getTitle(),
            studentId,
            profile != null ? profile.getFullName() : null,
            profile != null ? profile.getRollNumber() : null,
            app.getStudent().getEmail(),
            profile != null ? profile.getBranch() : null,
            profile != null ? profile.getBatch() : null,
            academic != null ? academic.getCgpa() : null,
            academic != null ? academic.getBacklogCount() : null,
            app.getStatus(),
            app.getAppliedAt(),
            app.getWithdrawnAt(),
            app.getWithdrawalReason(),
            app.getCriteriaVersion(),
            app.getAcademicVersion(),
            app.getResumeVersionId()
        );
    }

    private String normalizeFilter(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
