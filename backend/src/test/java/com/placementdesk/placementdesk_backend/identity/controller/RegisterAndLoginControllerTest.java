package com.placementdesk.placementdesk_backend.identity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.dto.LoginRequest;
import com.placementdesk.placementdesk_backend.identity.dto.RegisterRequest;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.identity.service.RegistrationService;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class RegisterAndLoginControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private RegistrationService registrationService;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        RegisterController registerController = new RegisterController(registrationService);
        LoginController loginController = new LoginController(authenticationManager, userRepository);

        mockMvc = MockMvcBuilders
            .standaloneSetup(registerController, loginController)
            .build();
    }

    @Test
    @DisplayName("Registration: returns 201 with pending approval state on valid student request")
    void registerShouldSucceedAndReturnPendingApproval() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Alice Student");
        request.setEmail("alice@college.edu");
        request.setPassword("SecurePass123!");
        request.setRollNumber("CS2026101");
        request.setBranch("CSE");
        request.setBatch("2026");

        Role role = new Role();
        role.setName(RoleName.STUDENT);

        User savedUser = new User();
        savedUser.setEmail("alice@college.edu");
        savedUser.setRole(role);
        savedUser.setAccountState(AccountState.PENDING_APPROVAL);

        when(registrationService.registerStudent(any(RegisterRequest.class))).thenReturn(savedUser);

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("alice@college.edu"))
            .andExpect(jsonPath("$.accountState").value("PENDING_APPROVAL"))
            .andExpect(jsonPath("$.message").value("Registration successful. Your account is pending TPO approval."));
    }

    @Test
    @DisplayName("Registration: returns 409 Conflict when email or roll is duplicate")
    void registerShouldReturnConflictOnDuplicate() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Alice Student");
        request.setEmail("duplicate@college.edu");
        request.setPassword("SecurePass123!");
        request.setRollNumber("CS2026101");
        request.setBranch("CSE");
        request.setBatch("2026");

        when(registrationService.registerStudent(any(RegisterRequest.class)))
            .thenThrow(new IllegalArgumentException("Email is already registered"));

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Email is already registered"));
    }

    @Test
    @DisplayName("Registration: returns 409 Conflict under concurrent unique constraint violation")
    void registerShouldReturnConflictOnDataIntegrityViolation() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Alice Student");
        request.setEmail("race@college.edu");
        request.setPassword("SecurePass123!");
        request.setRollNumber("CS2026101");
        request.setBranch("CSE");
        request.setBatch("2026");

        when(registrationService.registerStudent(any(RegisterRequest.class)))
            .thenThrow(new DataIntegrityViolationException("Duplicate key violation"));

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Email or roll number is already registered"));
    }

    @Test
    @DisplayName("Registration: returns 400 Bad Request on invalid input")
    void registerShouldReturnBadRequestOnMissingFields() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("invalid-email");
        request.setPassword("short");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Login: returns 200 with credentials and role on successful authentication")
    void loginShouldSucceedForValidCredentials() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("student@college.edu");
        request.setPassword("ValidPassword123!");

        Role role = new Role();
        role.setName(RoleName.STUDENT);

        User user = new User();
        user.setEmail("student@college.edu");
        user.setRole(role);
        user.setAccountState(AccountState.APPROVED);

        Authentication auth = mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenReturn(auth);
        when(userRepository.findByEmail("student@college.edu")).thenReturn(Optional.of(user));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("student@college.edu"))
            .andExpect(jsonPath("$.role").value("STUDENT"))
            .andExpect(jsonPath("$.accountState").value("APPROVED"));
    }

    @Test
    @DisplayName("Login: returns 401 Unauthorized on bad credentials")
    void loginShouldReturnUnauthorizedOnBadCredentials() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("student@college.edu");
        request.setPassword("WrongPassword!");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Invalid email or password"));
    }

    @Test
    @DisplayName("Login: returns 403 Forbidden with clear message when account is deactivated")
    void loginShouldReturnForbiddenOnDeactivatedAccount() throws Exception {
        LoginRequest request = new LoginRequest();
        request.setEmail("deactivated@college.edu");
        request.setPassword("ValidPassword123!");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
            .thenThrow(new LockedException("Account is locked"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error").value("Your account has been deactivated. Please contact the placement office."));
    }

    @Test
    @DisplayName("Me: returns 200 with user identity when authenticated")
    void meShouldReturnUserWhenAuthenticated() throws Exception {
        Authentication auth = mock(Authentication.class);
        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getPrincipal()).thenReturn("student@college.edu");
        when(auth.getName()).thenReturn("student@college.edu");

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(securityContext);

        Role role = new Role();
        role.setName(RoleName.STUDENT);

        User user = new User();
        user.setEmail("student@college.edu");
        user.setRole(role);
        user.setAccountState(AccountState.APPROVED);

        when(userRepository.findByEmail("student@college.edu")).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("student@college.edu"))
            .andExpect(jsonPath("$.role").value("STUDENT"));

        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Me: returns 401 when anonymous or unauthenticated")
    void meShouldReturnUnauthorizedWhenAnonymous() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Not logged in"));
    }

    @Test
    @DisplayName("Logout: invalidates session and returns 200 OK")
    void logoutShouldReturnOk() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Logged out successfully"));
    }
}
