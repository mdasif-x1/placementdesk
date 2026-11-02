package com.placementdesk.placementdesk_backend.identity.service;

import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.shared.constant.RoleName;

import com.placementdesk.placementdesk_backend.identity.dto.RegisterRequest;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository userRepository,
                               RoleRepository roleRepository,
                               StudentProfileRepository studentProfileRepository,
                               PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User registerStudent(RegisterRequest request) {
        String normalizedEmail = request.getEmail() != null
            ? request.getEmail().trim().toLowerCase(Locale.ROOT)
            : "";
        String normalizedRoll = request.getRollNumber() != null
            ? request.getRollNumber().trim()
            : "";
        String trimmedFullName = request.getFullName() != null
            ? request.getFullName().trim()
            : "";
        String trimmedBranch = request.getBranch() != null
            ? request.getBranch().trim()
            : "";
        String trimmedBatch = request.getBatch() != null
            ? request.getBatch().trim()
            : "";

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Email is already registered");
        }
        if (studentProfileRepository.existsByRollNumber(normalizedRoll)) {
            throw new IllegalArgumentException("Roll number is already registered");
        }

        Role studentRole = roleRepository.findByName(RoleName.STUDENT)
            .orElseThrow(() -> new IllegalStateException("STUDENT role not found"));

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(studentRole);
        user.setAccountState(AccountState.PENDING_APPROVAL);
        User savedUser = userRepository.save(user);

        StudentProfile profile = new StudentProfile();
        profile.setUser(savedUser);
        profile.setFullName(trimmedFullName);
        profile.setRollNumber(normalizedRoll);
        profile.setBranch(trimmedBranch);
        profile.setBatch(trimmedBatch);
        studentProfileRepository.save(profile);

        return savedUser;
    }
}
