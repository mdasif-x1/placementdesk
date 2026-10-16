package com.placementdesk.placementdesk_backend.identity.service;

import com.placementdesk.placementdesk_backend.identity.dto.RegisterRequest;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private RegistrationService registrationService;

    @BeforeEach
    void setUp() {
        registrationService = new RegistrationService(
            userRepository,
            roleRepository,
            studentProfileRepository,
            passwordEncoder
        );
    }

    @Test
    void registerStudentShouldCreatePendingUserAndProfile() {
        RegisterRequest request = createRequest();
        Role studentRole = new Role();
        studentRole.setId(1L);
        studentRole.setName(RoleName.STUDENT);

        when(userRepository.existsByEmail("student@example.com")).thenReturn(false);
        when(studentProfileRepository.existsByRollNumber("CS2026001")).thenReturn(false);
        when(roleRepository.findByName(RoleName.STUDENT)).thenReturn(Optional.of(studentRole));
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded_secret");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User registered = registrationService.registerStudent(request);

        assertEquals("student@example.com", registered.getEmail());
        assertEquals("encoded_secret", registered.getPasswordHash());
        assertEquals(RoleName.STUDENT, registered.getRole().getName());
        assertEquals(AccountState.PENDING_APPROVAL, registered.getAccountState());

        ArgumentCaptor<StudentProfile> profileCaptor = ArgumentCaptor.forClass(StudentProfile.class);
        verify(studentProfileRepository).save(profileCaptor.capture());

        StudentProfile savedProfile = profileCaptor.getValue();
        assertEquals("John Doe", savedProfile.getFullName());
        assertEquals("CS2026001", savedProfile.getRollNumber());
        assertEquals("CSE", savedProfile.getBranch());
        assertEquals("2026", savedProfile.getBatch());
        assertEquals(registered, savedProfile.getUser());
    }

    @Test
    void registerStudentShouldRejectDuplicateEmail() {
        RegisterRequest request = createRequest();
        when(userRepository.existsByEmail("student@example.com")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> registrationService.registerStudent(request)
        );

        assertEquals("Email is already registered", ex.getMessage());
        verify(userRepository, never()).save(any());
        verify(studentProfileRepository, never()).save(any());
    }

    @Test
    void registerStudentShouldRejectDuplicateRollNumber() {
        RegisterRequest request = createRequest();
        when(userRepository.existsByEmail("student@example.com")).thenReturn(false);
        when(studentProfileRepository.existsByRollNumber("CS2026001")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> registrationService.registerStudent(request)
        );

        assertEquals("Roll number is already registered", ex.getMessage());
        verify(userRepository, never()).save(any());
        verify(studentProfileRepository, never()).save(any());
    }

    @Test
    void registerStudentShouldThrowIfStudentRoleMissing() {
        RegisterRequest request = createRequest();
        when(userRepository.existsByEmail("student@example.com")).thenReturn(false);
        when(studentProfileRepository.existsByRollNumber("CS2026001")).thenReturn(false);
        when(roleRepository.findByName(RoleName.STUDENT)).thenReturn(Optional.empty());

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> registrationService.registerStudent(request)
        );

        assertEquals("STUDENT role not found", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    private RegisterRequest createRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("John Doe");
        request.setEmail("student@example.com");
        request.setPassword("Password123!");
        request.setRollNumber("CS2026001");
        request.setBranch("CSE");
        request.setBatch("2026");
        return request;
    }
}
