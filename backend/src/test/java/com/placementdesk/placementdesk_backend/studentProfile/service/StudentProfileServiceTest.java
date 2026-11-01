package com.placementdesk.placementdesk_backend.studentProfile.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.dto.InternshipSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProjectSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentCertificationRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentInternshipRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentProfileRepository profileRepository;

    @Mock
    private StudentProjectRepository projectRepository;

    @Mock
    private StudentInternshipRepository internshipRepository;

    @Mock
    private StudentCertificationRepository certificationRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private StudentProfileService profileService;

    @BeforeEach
    void setUp() {
        profileService = new StudentProfileService(
            userRepository,
            profileRepository,
            projectRepository,
            internshipRepository,
            certificationRepository,
            objectMapper
        );
    }

    @Test
    void saveDraftShouldSaveFieldsAndRemainInDraftState() {
        User user = new User();
        user.setId(1L);
        user.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(10L);
        profile.setUser(user);
        profile.setFullName("Old Name");
        profile.setProfileState(ProfileState.DRAFT);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(profileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));
        when(profileRepository.save(any(StudentProfile.class))).thenReturn(profile);

        ProfileSaveRequest request = new ProfileSaveRequest(
            "New Full Name",
            "+919876543210",
            "CSE",
            "2026",
            Set.of("Java", "Spring Boot"),
            "https://github.com/student",
            "https://linkedin.com/in/student",
            "https://portfolio.student.dev",
            List.of(),
            List.of(),
            List.of()
        );

        ProfileResponse response = profileService.saveDraft("student@example.com", request);

        assertEquals("New Full Name", profile.getFullName());
        assertEquals("+919876543210", profile.getPhoneNumber());
        assertEquals(ProfileState.DRAFT, profile.getProfileState());
        verify(profileRepository).save(profile);
    }

    @Test
    void saveDraftShouldRejectInternshipWithEndDateBeforeStartDate() {
        User user = new User();
        user.setId(1L);
        user.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(10L);
        profile.setUser(user);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(profileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));

        InternshipSaveRequest badInternship = new InternshipSaveRequest(
            "Acme Corp",
            "Intern",
            LocalDate.of(2026, 6, 1),
            LocalDate.of(2026, 5, 1), // Before start date
            "Worked on backend"
        );

        ProfileSaveRequest request = new ProfileSaveRequest(
            "Name",
            "+919876543210",
            "CSE",
            "2026",
            Set.of(),
            null,
            null,
            null,
            List.of(),
            List.of(badInternship),
            List.of()
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> profileService.saveDraft("student@example.com", request)
        );

        assertEquals("Internship end date cannot be before its start date", ex.getMessage());
    }

    @Test
    void submitShouldFailWhenRequiredFieldsAreMissing() {
        User user = new User();
        user.setId(1L);
        user.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(10L);
        profile.setUser(user);
        profile.setFullName("John Doe");
        profile.setRollNumber("CS2026001");
        profile.setBranch("CSE");
        profile.setBatch("2026");
        profile.setPhoneNumber(null); // Missing required field

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(profileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> profileService.submit("student@example.com")
        );

        assertTrue(ex.getMessage().contains("Phone number"));
        assertEquals(ProfileState.DRAFT, profile.getProfileState());
    }

    @Test
    void submitShouldTransitionToSubmittedWhenAllRequiredFieldsPresent() {
        User user = new User();
        user.setId(1L);
        user.setEmail("student@example.com");

        StudentProfile profile = new StudentProfile();
        profile.setId(10L);
        profile.setUser(user);
        profile.setFullName("John Doe");
        profile.setRollNumber("CS2026001");
        profile.setBranch("CSE");
        profile.setBatch("2026");
        profile.setPhoneNumber("+919876543210");
        profile.setProfileState(ProfileState.DRAFT);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(profileRepository.findByUser_Id(1L)).thenReturn(Optional.of(profile));
        when(profileRepository.save(any(StudentProfile.class))).thenReturn(profile);

        ProfileResponse response = profileService.submit("student@example.com");

        assertEquals(ProfileState.SUBMITTED, profile.getProfileState());
        verify(profileRepository).save(profile);
    }

    @Test
    void isProfileCompleteShouldReturnTrueOnlyWhenRequiredFieldsPresent() {
        User user = new User();
        user.setId(1L);
        user.setEmail("student@example.com");

        StudentProfile incomplete = new StudentProfile();
        incomplete.setId(10L);
        incomplete.setFullName("John");
        incomplete.setPhoneNumber(null);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(user));
        when(profileRepository.findByUser_Id(1L)).thenReturn(Optional.of(incomplete));

        assertFalse(profileService.isProfileComplete("student@example.com"));

        incomplete.setRollNumber("CS2026001");
        incomplete.setBranch("CSE");
        incomplete.setBatch("2026");
        incomplete.setPhoneNumber("+919876543210");

        assertTrue(profileService.isProfileComplete("student@example.com"));
    }
}
