package com.placementdesk.placementdesk_backend.studentProfile.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileChecklistItemResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class StudentProfileService {

    private static final TypeReference<Set<String>> STRING_SET_TYPE =
        new TypeReference<>() {};

    private final UserRepository userRepository;
    private final StudentProfileRepository profileRepository;
    private final ObjectMapper objectMapper;

    public StudentProfileService(
        UserRepository userRepository,
        StudentProfileRepository profileRepository,
        ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(String email) {
        return toResponse(findMyProfile(email));
    }

    @Transactional
    public ProfileResponse saveDraft(
        String email,
        ProfileSaveRequest request
    ) {
        StudentProfile profile = findMyProfile(email);

        if (request.fullName() != null) {
            profile.setFullName(request.fullName().trim());
        }

        if (request.phoneNumber() != null) {
            profile.setPhoneNumber(blankToNull(request.phoneNumber()));
        }

        if (request.branch() != null) {
            profile.setBranch(request.branch().trim());
        }

        if (request.batch() != null) {
            profile.setBatch(request.batch().trim());
        }

        if (request.skills() != null) {
            profile.setSkills(serializeSkills(request.skills()));
        }

        if (request.githubUrl() != null) {
            profile.setGithubUrl(validateAndNormalizeUrl(
                "GitHub URL", request.githubUrl()
            ));
        }

        if (request.linkedinUrl() != null) {
            profile.setLinkedinUrl(validateAndNormalizeUrl(
                "LinkedIn URL", request.linkedinUrl()
            ));
        }

        if (request.portfolioUrl() != null) {
            profile.setPortfolioUrl(validateAndNormalizeUrl(
                "Portfolio URL", request.portfolioUrl()
            ));
        }

        profile.setProfileState(ProfileState.DRAFT);

        return toResponse(profileRepository.save(profile));
    }

    @Transactional
    public ProfileResponse submit(String email) {
        StudentProfile profile = findMyProfile(email);
        List<ProfileChecklistItemResponse> checklist =
            buildChecklist(profile);

        List<String> missingRequiredFields = checklist.stream()
            .filter(ProfileChecklistItemResponse::required)
            .filter(item -> !item.complete())
            .map(ProfileChecklistItemResponse::label)
            .toList();

        if (!missingRequiredFields.isEmpty()) {
            throw new IllegalArgumentException(
                "Complete these required profile fields before submitting: "
                    + String.join(", ", missingRequiredFields)
            );
        }

        profile.setProfileState(ProfileState.SUBMITTED);

        return toResponse(profileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public boolean isProfileComplete(String email) {
        StudentProfile profile = findMyProfile(email);

        return buildChecklist(profile).stream()
            .filter(ProfileChecklistItemResponse::required)
            .allMatch(ProfileChecklistItemResponse::complete);
    }

    private StudentProfile findMyProfile(String email) {
        User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                new IllegalArgumentException("Authenticated account not found")
            );

        return profileRepository.findByUser_Id(user.getId())
            .orElseThrow(() ->
                new IllegalArgumentException("Student profile not found")
            );
    }

    private ProfileResponse toResponse(StudentProfile profile) {
        Set<String> skills = deserializeSkills(profile.getSkills());
        List<ProfileChecklistItemResponse> checklist =
            buildChecklist(profile);

        long requiredCount = checklist.stream()
            .filter(ProfileChecklistItemResponse::required)
            .count();

        long completedRequiredCount = checklist.stream()
            .filter(ProfileChecklistItemResponse::required)
            .filter(ProfileChecklistItemResponse::complete)
            .count();

        int completenessPercentage = requiredCount == 0
            ? 100
            : (int) (completedRequiredCount * 100 / requiredCount);

        return new ProfileResponse(
            profile.getId(),
            profile.getFullName(),
            profile.getRollNumber(),
            profile.getBranch(),
            profile.getBatch(),
            profile.getPhoneNumber(),
            skills,
            profile.getGithubUrl(),
            profile.getLinkedinUrl(),
            profile.getPortfolioUrl(),
            profile.getProfileState(),
            completenessPercentage,
            checklist
        );
    }

    private List<ProfileChecklistItemResponse> buildChecklist(
        StudentProfile profile
    ) {
        List<ProfileChecklistItemResponse> checklist = new ArrayList<>();

        checklist.add(item(
            "fullName", "Full name", profile.getFullName(), true
        ));
        checklist.add(item(
            "rollNumber", "Roll number", profile.getRollNumber(), true
        ));
        checklist.add(item(
            "branch", "Branch", profile.getBranch(), true
        ));
        checklist.add(item(
            "batch", "Batch", profile.getBatch(), true
        ));
        checklist.add(item(
            "phoneNumber", "Phone number", profile.getPhoneNumber(), true
        ));
        checklist.add(new ProfileChecklistItemResponse(
            "skills",
            "Skills",
            !deserializeSkills(profile.getSkills()).isEmpty(),
            false
        ));
        checklist.add(optionalItem(
            "githubUrl", "GitHub link", profile.getGithubUrl()
        ));
        checklist.add(optionalItem(
            "linkedinUrl", "LinkedIn link", profile.getLinkedinUrl()
        ));
        checklist.add(optionalItem(
            "portfolioUrl", "Portfolio link", profile.getPortfolioUrl()
        ));

        return checklist;
    }

    private ProfileChecklistItemResponse item(
        String key,
        String label,
        String value,
        boolean required
    ) {
        return new ProfileChecklistItemResponse(
            key,
            label,
            value != null && !value.isBlank(),
            required
        );
    }

    private ProfileChecklistItemResponse optionalItem(
        String key,
        String label,
        String value
    ) {
        return item(key, label, value, false);
    }

    private String serializeSkills(Set<String> skills) {
        Set<String> normalizedSkills = new LinkedHashSet<>();

        for (String skill : skills) {
            if (skill != null && !skill.isBlank()) {
                normalizedSkills.add(skill.trim());
            }
        }

        try {
            return objectMapper.writeValueAsString(normalizedSkills);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not save profile skills");
        }
    }

    private Set<String> deserializeSkills(String skills) {
        if (skills == null || skills.isBlank()) {
            return Set.of();
        }

        try {
            return objectMapper.readValue(skills, STRING_SET_TYPE);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                "Saved profile skills could not be read"
            );
        }
    }

    private String validateAndNormalizeUrl(String label, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        try {
            URI uri = URI.create(normalized);
            String scheme = uri.getScheme();

            boolean validScheme =
                "http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme);

            if (!validScheme || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }

            return uri.toASCIIString();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                label + " must be a valid HTTP or HTTPS URL"
            );
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
