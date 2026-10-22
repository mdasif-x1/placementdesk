package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.math.BigDecimal;

public record RoundParticipantResponse(
    Long studentId,
    String fullName,
    String email,
    String rollNumber,
    String branch,
    String batch,
    BigDecimal cgpa,
    Long applicationId,
    String qualificationStatus, // PENDING, QUALIFIED, REJECTED, ON_HOLD, ATTENDED, ABSENT
    String score,
    String remarks,
    Long resultId,
    Integer version,
    Boolean isCorrected
) {
    public RoundParticipantResponse(
        Long studentId,
        String fullName,
        String email,
        String rollNumber,
        String branch,
        String batch,
        BigDecimal cgpa,
        Long applicationId,
        String qualificationStatus,
        String score,
        String remarks
    ) {
        this(studentId, fullName, email, rollNumber, branch, batch, cgpa, applicationId, qualificationStatus, score, remarks, null, null, false);
    }
}
