package com.placementdesk.placementdesk_backend.identity.security;

import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    private CustomUserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        userDetailsService = new CustomUserDetailsService(userRepository);
    }

    @Test
    @DisplayName("Should normalize email by trimming and lowercasing when loading user by username")
    void testLoadUserByUsernameNormalizesEmail() {
        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User user = new User();
        user.setEmail("tpo@college.edu");
        user.setPasswordHash("hashed_value");
        user.setRole(tpoRole);
        user.setAccountState(AccountState.APPROVED);

        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("  TPO@COLLEGE.EDU  ");

        assertNotNull(details);
        assertEquals("tpo@college.edu", details.getUsername());
        verify(userRepository, times(1)).findByEmail("tpo@college.edu");
    }

    @Test
    @DisplayName("Should throw UsernameNotFoundException when user does not exist")
    void testLoadUserByUsernameThrowsExceptionWhenNotFound() {
        when(userRepository.findByEmail("unknown@college.edu")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () ->
            userDetailsService.loadUserByUsername("unknown@college.edu")
        );
    }

    @Test
    @DisplayName("Should mark account as locked when accountState is DEACTIVATED")
    void testLoadUserByUsernameLocksDeactivatedAccount() {
        Role tpoRole = new Role();
        tpoRole.setName(RoleName.TPO);

        User user = new User();
        user.setEmail("deactivated@college.edu");
        user.setPasswordHash("hash_val");
        user.setRole(tpoRole);
        user.setAccountState(AccountState.DEACTIVATED);

        when(userRepository.findByEmail("deactivated@college.edu")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("deactivated@college.edu");

        assertNotNull(details);
        assertFalse(details.isAccountNonLocked(), "Deactivated account must have accountNonLocked = false");
    }

    @Test
    @DisplayName("Should verify BCryptPasswordEncoder matches raw and encoded password correctly")
    void testBCryptPasswordEncoderVerification() {
        org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder encoder =
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();

        String rawSecret = "CorrectSecurePassword123!";
        String encoded = encoder.encode(rawSecret);

        assertTrue(encoder.matches(rawSecret, encoded));
        assertFalse(encoder.matches("WrongPassword123!", encoded));
        assertTrue(encoded.startsWith("$2a$10$") || encoded.startsWith("$2b$10$") || encoded.startsWith("$2y$10$"));
    }
}
