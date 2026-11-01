package com.placementdesk.placementdesk_backend.studentProfile.dto;

import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;

import java.util.List;
import java.util.Set;


public record ProfileResponse(
    Long profileId,
    String fullName,
    String rollNumber,
    String branch,
    String batch,
    String phoneNumber,
    Set<String> skills,
    String githubUrl,
    String linkedinUrl,
    String portfolioUrl,
    ProfileState state,
    int completenessPercentage,
    List<ProfileChecklistItemResponse> completenessChecklist,
    List<ProjectResponse> projects,
    List<InternshipResponse> internships,
    List<CertificationResponse> certifications
) {
}
