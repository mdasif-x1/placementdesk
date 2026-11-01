package com.placementdesk.placementdesk_backend.identity.dto;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicRecordResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentResume.dto.StudentResumeResponse;
import org.springframework.data.domain.Page;

public record TpoStudentDetailResponse(
    StudentAccountSummary account,
    ProfileResponse profile,
    AcademicRecordResponse academicRecord,
    Page<StudentResumeResponse> resumes
) {
}
