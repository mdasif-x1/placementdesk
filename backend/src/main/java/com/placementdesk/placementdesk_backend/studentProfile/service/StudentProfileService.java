package com.placementdesk.placementdesk_backend.studentProfile.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.dto.CertificationResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.CertificationSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.dto.InternshipResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.InternshipSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileChecklistItemResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProjectResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProjectSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentCertification;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentInternship;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProject;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentCertificationRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentInternshipRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDate;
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
    private final StudentProjectRepository projectRepository;
    private final StudentInternshipRepository internshipRepository;
    private final StudentCertificationRepository certificationRepository;
    private final ObjectMapper objectMapper;

    public StudentProfileService(
        UserRepository userRepository,
        StudentProfileRepository profileRepository,
        StudentProjectRepository projectRepository,
        StudentInternshipRepository internshipRepository,
        StudentCertificationRepository certificationRepository,
        ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.projectRepository = projectRepository;
        this.internshipRepository = internshipRepository;
        this.certificationRepository = certificationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(String email) {
        return toResponse(findMyProfile(email));
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfileByStudentEmail(String studentEmail) {
        return toResponse(findMyProfile(studentEmail));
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

        if (request.projects() != null) {
            replaceProjects(profile, request.projects());
        }

        if (request.internships() != null) {
            replaceInternships(profile, request.internships());
        }

        if (request.certifications() != null) {
            replaceCertifications(profile, request.certifications());
        }

        profile.setProfileState(ProfileState.DRAFT);
        profileRepository.save(profile);

        return toResponse(profile);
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
        profileRepository.save(profile);

        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public boolean isProfileComplete(String email) {
        StudentProfile profile = findMyProfile(email);

        return buildChecklist(profile).stream()
            .filter(ProfileChecklistItemResponse::required)
            .allMatch(ProfileChecklistItemResponse::complete);
    }

    private void replaceProjects(
        StudentProfile profile,
        List<ProjectSaveRequest> requests
    ) {
        projectRepository.deleteAllByStudentProfileId(profile.getId());

        List<StudentProject> projects = new ArrayList<>();
        int displayOrder = 0;

        for (ProjectSaveRequest request : requests) {
            if (request == null || isEmptyProject(request)) {
                continue;
            }

            StudentProject project = new StudentProject();
            project.setStudentProfile(profile);
            project.setProjectName(request.projectName());
            project.setDescription(request.description());
            project.setTechnologies(request.technologies());
            project.setRepositoryUrl(validateAndNormalizeUrl(
                "Project repository URL", request.repositoryUrl()
            ));
            project.setLiveUrl(validateAndNormalizeUrl(
                "Project live URL", request.liveUrl()
            ));
            project.setDisplayOrder(displayOrder++);

            projects.add(project);
        }

        projectRepository.saveAll(projects);
    }

    private void replaceInternships(
        StudentProfile profile,
        List<InternshipSaveRequest> requests
    ) {
        internshipRepository.deleteAllByStudentProfileId(profile.getId());

        List<StudentInternship> internships = new ArrayList<>();
        int displayOrder = 0;

        for (InternshipSaveRequest request : requests) {
            if (request == null || isEmptyInternship(request)) {
                continue;
            }

            if (request.endDate() != null
                && request.startDate() != null
                && request.endDate().isBefore(request.startDate())) {
                throw new IllegalArgumentException(
                    "Internship end date cannot be before its start date"
                );
            }

            StudentInternship internship = new StudentInternship();
            internship.setStudentProfile(profile);
            internship.setOrganizationName(request.organizationName());
            internship.setRole(request.role());
            internship.setStartDate(request.startDate());
            internship.setEndDate(request.endDate());
            internship.setDescription(blankToNull(request.description()));
            internship.setDisplayOrder(displayOrder++);

            internships.add(internship);
        }

        internshipRepository.saveAll(internships);
    }

    private void replaceCertifications(
        StudentProfile profile,
        List<CertificationSaveRequest> requests
    ) {
        certificationRepository.deleteAllByStudentProfileId(profile.getId());

        List<StudentCertification> certifications = new ArrayList<>();
        int displayOrder = 0;

        for (CertificationSaveRequest request : requests) {
            if (request == null || isEmptyCertification(request)) {
                continue;
            }

            StudentCertification certification =
                new StudentCertification();

            certification.setStudentProfile(profile);
            certification.setCertificationName(
                request.certificationName()
            );
            certification.setIssuingOrganization(
                request.issuingOrganization()
            );
            certification.setIssueDate(request.issueDate());
            certification.setCredentialUrl(validateAndNormalizeUrl(
                "Certification credential URL", request.credentialUrl()
            ));
            certification.setDisplayOrder(displayOrder++);

            certifications.add(certification);
        }

        certificationRepository.saveAll(certifications);
    }

    private boolean isEmptyProject(ProjectSaveRequest request) {
        return isBlank(request.projectName())
            && isBlank(request.description())
            && isBlank(request.technologies())
            && isBlank(request.repositoryUrl())
            && isBlank(request.liveUrl());
    }

    private boolean isEmptyInternship(InternshipSaveRequest request) {
        return isBlank(request.organizationName())
            && isBlank(request.role())
            && request.startDate() == null
            && request.endDate() == null
            && isBlank(request.description());
    }

    private boolean isEmptyCertification(
        CertificationSaveRequest request
    ) {
        return isBlank(request.certificationName())
            && isBlank(request.issuingOrganization())
            && request.issueDate() == null
            && isBlank(request.credentialUrl());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private StudentProfile findMyProfile(String email) {
        User user = userRepository.findByEmail(email)
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Authenticated account not found"
                )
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

        List<ProjectResponse> projects =
            projectRepository
                .findAllByStudentProfileIdOrderByDisplayOrderAscIdAsc(
                    profile.getId()
                )
                .stream()
                .map(project -> new ProjectResponse(
                    project.getId(),
                    project.getProjectName(),
                    project.getDescription(),
                    project.getTechnologies(),
                    project.getRepositoryUrl(),
                    project.getLiveUrl(),
                    project.getDisplayOrder()
                ))
                .toList();

        List<InternshipResponse> internships =
            internshipRepository
                .findAllByStudentProfileIdOrderByDisplayOrderAscIdAsc(
                    profile.getId()
                )
                .stream()
                .map(internship -> new InternshipResponse(
                    internship.getId(),
                    internship.getOrganizationName(),
                    internship.getRole(),
                    internship.getStartDate(),
                    internship.getEndDate(),
                    internship.getDescription(),
                    internship.getDisplayOrder()
                ))
                .toList();

        List<CertificationResponse> certifications =
            certificationRepository
                .findAllByStudentProfileIdOrderByDisplayOrderAscIdAsc(
                    profile.getId()
                )
                .stream()
                .map(certification -> new CertificationResponse(
                    certification.getId(),
                    certification.getCertificationName(),
                    certification.getIssuingOrganization(),
                    certification.getIssueDate(),
                    certification.getCredentialUrl(),
                    certification.getDisplayOrder()
                ))
                .toList();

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
            checklist,
            projects,
            internships,
            certifications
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
