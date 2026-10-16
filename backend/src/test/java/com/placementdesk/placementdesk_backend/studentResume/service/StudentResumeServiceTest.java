package com.placementdesk.placementdesk_backend.studentResume.service;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import com.placementdesk.placementdesk_backend.studentResume.dto.StudentResumeResponse;
import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeSelection;
import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeVersion;
import com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeSelectionRepository;
import com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeVersionRepository;
import com.placementdesk.placementdesk_backend.studentResume.storage.SupabaseStorageClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentResumeServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    @Mock
    private StudentResumeVersionRepository resumeVersionRepository;

    @Mock
    private StudentResumeSelectionRepository selectionRepository;

    @Mock
    private ResumeFileValidator fileValidator;

    @Mock
    private SupabaseStorageClient storageClient;

    private StudentResumeService resumeService;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager transactionManager = new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(TransactionStatus status) {}

            @Override
            public void rollback(TransactionStatus status) {}
        };

        resumeService = new StudentResumeService(
            userRepository,
            studentProfileRepository,
            resumeVersionRepository,
            selectionRepository,
            fileValidator,
            storageClient,
            transactionManager
        );
    }

    @Test
    void createMyResumeDownloadUrlShouldEnforceOwnership() {
        StudentResumeVersion resume = new StudentResumeVersion(
            new StudentProfile(),
            1,
            "students/42/resumes/unique-uuid.pdf",
            "resume.pdf",
            "sha256hash",
            1024L,
            new User()
        );

        when(resumeVersionRepository.findByIdAndStudentProfile_User_Email(10L, "student@example.com"))
            .thenReturn(Optional.of(resume));
        when(storageClient.createSignedDownloadUrl("students/42/resumes/unique-uuid.pdf"))
            .thenReturn("https://storage.example.com/signed-url");

        String url = resumeService.createMyResumeDownloadUrl("student@example.com", 10L);

        assertEquals("https://storage.example.com/signed-url", url);
    }

    @Test
    void createMyResumeDownloadUrlShouldRejectWhenResumeNotOwnedByStudent() {
        when(resumeVersionRepository.findByIdAndStudentProfile_User_Email(10L, "other@example.com"))
            .thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> resumeService.createMyResumeDownloadUrl("other@example.com", 10L)
        );

        assertEquals("Resume version not found for this student", ex.getMessage());
    }

    @Test
    void requireActiveResumeVersionIdForApplicationShouldReturnActiveResume() {
        User student = new User();
        student.setId(1L);
        student.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(42L);

        StudentResumeSelection selection = new StudentResumeSelection(42L, 100L, LocalDateTime.now());
        StudentResumeVersion resume = new StudentResumeVersion(
            profile,
            1,
            "students/42/resumes/key.pdf",
            "resume.pdf",
            "checksum",
            1024L,
            student
        );
        org.springframework.test.util.ReflectionTestUtils.setField(resume, "id", 100L);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));
        when(studentProfileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));
        when(selectionRepository.findById(42L)).thenReturn(Optional.of(selection));
        when(resumeVersionRepository.findByIdAndStudentProfile_Id(100L, 42L))
            .thenReturn(Optional.of(resume));

        Long activeId = resumeService.requireActiveResumeVersionIdForApplication("student@example.com");
        assertEquals(100L, activeId);
    }

    @Test
    void requireActiveResumeVersionIdForApplicationShouldThrowWhenNoSelection() {
        User student = new User();
        student.setId(1L);
        student.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(42L);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));
        when(studentProfileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));
        when(selectionRepository.findById(42L)).thenReturn(Optional.empty());

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> resumeService.requireActiveResumeVersionIdForApplication("student@example.com")
        );

        assertEquals("Select a resume before applying", ex.getMessage());
    }

    @Test
    void uploadResumeShouldCalculateChecksumGenerateKeyAndSelectAsActive() throws IOException {
        User student = new User();
        student.setId(1L);
        student.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(42L);

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "MyResume.pdf",
            "application/pdf",
            "%PDF-1.4 test resume content".getBytes()
        );

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(student));
        when(studentProfileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));
        when(resumeVersionRepository.findTopByStudentProfile_IdOrderByVersionNumberDesc(42L))
            .thenReturn(Optional.empty());
        when(studentProfileRepository.findById(42L)).thenReturn(Optional.of(profile));
        when(userRepository.findById(1L)).thenReturn(Optional.of(student));

        when(resumeVersionRepository.saveAndFlush(any(StudentResumeVersion.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(selectionRepository.findById(42L)).thenReturn(Optional.empty());

        StudentResumeResponse response = resumeService.uploadResume("student@example.com", file);

        verify(fileValidator).validate(file);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(storageClient).uploadPdf(keyCaptor.capture(), eq(file.getBytes()));
        assertTrue(keyCaptor.getValue().startsWith("students/42/"));
        assertTrue(keyCaptor.getValue().endsWith(".pdf"));

        ArgumentCaptor<StudentResumeSelection> selectionCaptor =
            ArgumentCaptor.forClass(StudentResumeSelection.class);
        verify(selectionRepository).save(selectionCaptor.capture());
        assertEquals(42L, selectionCaptor.getValue().getStudentProfileId());

        assertTrue(response.active());
        assertEquals("MyResume.pdf", response.originalFileName());
        assertEquals(1, response.versionNumber());
    }
}
