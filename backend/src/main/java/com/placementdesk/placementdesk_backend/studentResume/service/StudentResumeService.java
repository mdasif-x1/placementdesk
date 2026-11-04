package com.placementdesk.placementdesk_backend.studentResume.service;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import com.placementdesk.placementdesk_backend.studentResume.dto.StudentResumeResponse;
import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeSelection;
import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeVersion;
import com.placementdesk.placementdesk_backend.studentResume.exception.ResumeUploadException;
import com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeSelectionRepository;
import com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeVersionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import com.placementdesk.placementdesk_backend.studentResume.storage.SupabaseStorageClient;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentResumeService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final StudentResumeVersionRepository resumeVersionRepository;
    private final StudentResumeSelectionRepository selectionRepository;
    private final ResumeFileValidator fileValidator;
    private final SupabaseStorageClient storageClient;
    private final TransactionTemplate transactionTemplate;

    public StudentResumeService(
        UserRepository userRepository,
        StudentProfileRepository studentProfileRepository,
        StudentResumeVersionRepository resumeVersionRepository,
        StudentResumeSelectionRepository selectionRepository,
        ResumeFileValidator fileValidator,
        SupabaseStorageClient storageClient,
        PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.selectionRepository = selectionRepository;
        this.fileValidator = fileValidator;
        this.storageClient = storageClient;
        this.transactionTemplate =
            new TransactionTemplate(transactionManager);
    }

    public StudentResumeResponse uploadResume(
        String studentEmail,
        MultipartFile file
    ) throws IOException {
        fileValidator.validate(file);

        User student = requireUser(studentEmail);
        StudentProfile profile = requireStudentProfile(student);
        Long profileId = profile.getId();
        Long studentId = student.getId();

        int nextVersion = resumeVersionRepository
            .findTopByStudentProfile_IdOrderByVersionNumberDesc(profileId)
            .map(resume -> resume.getVersionNumber() + 1)
            .orElse(1);

        String originalFileName = safeFileName(file.getOriginalFilename());
        String storageKey = "students/" + profileId + "/"
            + UUID.randomUUID() + ".pdf";
        String checksum = calculateSha256(file.getBytes());

        // A unique key plus x-upsert=false prevents overwriting old files.
        try {
            storageClient.uploadPdf(storageKey, file.getBytes());
        } catch (Exception e) {
            throw new ResumeUploadException(
                "We couldn't upload your resume right now. Please try again.",
                e
            );
        }

        StudentResumeResponse savedResponse =
            transactionTemplate.execute(status -> {
                StudentProfile managedProfile =
                    studentProfileRepository.findById(profileId)
                        .orElseThrow(() ->
                            new IllegalArgumentException(
                                "Student profile not found"
                            )
                        );

                User managedStudent = userRepository.findById(studentId)
                    .orElseThrow(() ->
                        new IllegalArgumentException(
                            "Student account not found"
                        )
                    );

                StudentResumeVersion resume =
                    new StudentResumeVersion(
                        managedProfile,
                        nextVersion,
                        storageKey,
                        originalFileName,
                        checksum,
                        file.getSize(),
                        managedStudent
                    );

                StudentResumeVersion savedResume =
                    resumeVersionRepository.saveAndFlush(resume);

                StudentResumeSelection selection =
                    selectionRepository.findById(profileId)
                        .orElseGet(() ->
                            new StudentResumeSelection(
                                profileId,
                                savedResume.getId(),
                                LocalDateTime.now()
                            )
                        );

                selection.setResumeVersionId(savedResume.getId());
                selection.setSelectedAt(LocalDateTime.now());
                selectionRepository.save(selection);

                return toResponse(savedResume, true);
            });

        if (savedResponse == null) {
            throw new IllegalStateException(
                "Resume metadata could not be saved"
            );
        }

        return savedResponse;
    }

    public Page<StudentResumeResponse> getMyResumes(
        String studentEmail,
        Pageable pageable
    ) {
        StudentProfile profile =
            requireStudentProfile(requireUser(studentEmail));

        Long activeResumeId = selectionRepository
            .findById(profile.getId())
            .map(StudentResumeSelection::getResumeVersionId)
            .orElse(null);

        return resumeVersionRepository
            .findByStudentProfile_User_EmailOrderByVersionNumberDesc(
                studentEmail,
                pageable
            )
            .map(resume -> toResponse(
                resume,
                resume.getId().equals(activeResumeId)
            ));
    }

    public StudentResumeResponse selectActiveResume(
        String studentEmail,
        Long resumeVersionId
    ) {
        StudentProfile profile =
            requireStudentProfile(requireUser(studentEmail));

        StudentResumeVersion resume = resumeVersionRepository
            .findByIdAndStudentProfile_Id(
                resumeVersionId,
                profile.getId()
            )
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Resume version not found for this student"
                )
            );

        StudentResumeResponse selectedResponse =
            transactionTemplate.execute(status -> {
                StudentResumeSelection selection =
                    selectionRepository.findById(profile.getId())
                        .orElseGet(() ->
                            new StudentResumeSelection(
                                profile.getId(),
                                resume.getId(),
                                LocalDateTime.now()
                            )
                        );

                selection.setResumeVersionId(resume.getId());
                selection.setSelectedAt(LocalDateTime.now());
                selectionRepository.save(selection);

                return toResponse(resume, true);
            });

        if (selectedResponse == null) {
            throw new IllegalStateException(
                "Active resume selection could not be saved"
            );
        }

        return selectedResponse;
    }

    @Transactional(readOnly = true)
    public Long requireActiveResumeVersionIdForApplication(
        String studentEmail
    ) {
        StudentProfile profile =
            requireStudentProfile(requireUser(studentEmail));

        StudentResumeSelection selection = selectionRepository
            .findById(profile.getId())
            .orElseThrow(() ->
                new IllegalStateException(
                    "Select a resume before applying"
                )
            );

        StudentResumeVersion resume = resumeVersionRepository
            .findByIdAndStudentProfile_Id(
                selection.getResumeVersionId(),
                profile.getId()
            )
            .orElseThrow(() ->
                new IllegalStateException(
                    "The active resume selection is invalid"
                )
            );

        return resume.getId();
    }

    public String createMyResumeDownloadUrl(
        String studentEmail,
        Long resumeVersionId
    ) {
        StudentResumeVersion resume = resumeVersionRepository
            .findByIdAndStudentProfile_User_Email(
                resumeVersionId,
                studentEmail
            )
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Resume version not found for this student"
                )
            );

        return storageClient.createSignedDownloadUrl(
            resume.getStorageKey()
        );
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Authenticated account not found"
                )
            );
    }

    private StudentProfile requireStudentProfile(User student) {
        return studentProfileRepository
            .findByUser_Id(student.getId())
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Student profile not found"
                )
            );
    }

    private StudentResumeResponse toResponse(
        StudentResumeVersion resume,
        boolean active
    ) {
        return new StudentResumeResponse(
            resume.getId(),
            resume.getVersionNumber(),
            resume.getOriginalFileName(),
            resume.getContentType(),
            resume.getChecksumSha256(),
            resume.getSizeBytes(),
            resume.getCreatedAt(),
            active
        );
    }

    private String safeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new IllegalArgumentException(
                "Resume filename is required"
            );
        }

        String normalized = originalFileName.replace('\\', '/');
        String fileName = normalized.substring(
            normalized.lastIndexOf('/') + 1
        );

        if (fileName.length() > 255) {
            throw new IllegalArgumentException(
                "Resume filename must be 255 characters or fewer"
            );
        }

        return fileName;
    }

    private String calculateSha256(byte[] fileBytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(fileBytes);

            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                "SHA-256 is unavailable",
                exception
            );
        }
    }
}
