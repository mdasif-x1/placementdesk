package com.placementdesk.placementdesk_backend.dashboard.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicCorrectionRequestRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.dashboard.dto.StudentDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.dto.TpoDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.SchedulingReconciliationIssueRepository;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileChecklistItemResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final UserRepository userRepository;
    private final StudentProfileService studentProfileService;
    private final AcademicVerificationService academicVerificationService;
    private final AcademicRecordRepository academicRecordRepository;
    private final AcademicCorrectionRequestRepository academicCorrectionRequestRepository;
    private final DriveDraftRepository driveDraftRepository;
    private final InterviewAllocationRepository interviewAllocationRepository;
    private final SchedulingReconciliationIssueRepository schedulingReconciliationIssueRepository;
    private final PlacementOfferRepository placementOfferRepository;
    private final InterviewSessionRepository interviewSessionRepository;

    public StudentDashboardSummaryResponse getStudentDashboardSummary(String studentEmail) {
        LocalDateTime now = LocalDateTime.now();
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + studentEmail));

        // 1. Profile Summary
        StudentDashboardSummaryResponse.ProfileSummaryDto profileSummary;
        try {
            ProfileResponse profile = studentProfileService.getMyProfile(studentEmail);
            List<String> missing = profile.completenessChecklist().stream()
                .filter(item -> item.required() && !item.complete())
                .map(ProfileChecklistItemResponse::label)
                .toList();

            boolean isComplete = missing.isEmpty() && "SUBMITTED".equalsIgnoreCase(profile.state().name());
            String nextAction = isComplete
                ? "Profile ready for campus placements"
                : (missing.isEmpty() ? "Submit finalized profile" : "Complete " + missing.get(0));

            profileSummary = new StudentDashboardSummaryResponse.ProfileSummaryDto(
                profile.state().name(),
                profile.completenessPercentage(),
                isComplete,
                missing,
                nextAction,
                "/profile"
            );
        } catch (Exception ex) {
            profileSummary = new StudentDashboardSummaryResponse.ProfileSummaryDto(
                "DRAFT",
                0,
                false,
                List.of("Personal Information", "Academic History"),
                "Complete profile onboarding",
                "/profile"
            );
        }

        // 2. Academic Summary
        StudentDashboardSummaryResponse.AcademicSummaryDto academicSummary = academicVerificationService.getMyRecord(studentEmail)
            .map(record -> {
                boolean hasPendingCorrection = academicCorrectionRequestRepository.existsByAcademicRecord_IdAndStatus(
                    record.id(), AcademicCorrectionStatus.PENDING
                );

                String status = record.status().name();
                String label;
                String targetUrl = "/academics";

                if (hasPendingCorrection) {
                    label = "Correction Review Pending";
                    targetUrl = "/academic-corrections";
                } else if (record.status() == AcademicVerificationStatus.VERIFIED) {
                    label = "Verified by Placement Office";
                } else if (record.status() == AcademicVerificationStatus.PENDING_VERIFICATION) {
                    label = "Verification Pending";
                } else {
                    label = "Verification Rejected";
                }

                return new StudentDashboardSummaryResponse.AcademicSummaryDto(
                    status,
                    label,
                    hasPendingCorrection,
                    targetUrl
                );
            })
            .orElseGet(() -> new StudentDashboardSummaryResponse.AcademicSummaryDto(
                "NOT_SUBMITTED",
                "Not Submitted",
                false,
                "/academics"
            ));

        // 3. Active Eligible Drives
        long eligibleDrivesCount = driveDraftRepository.countByStatusAndApplicationDeadlineAfter("PUBLISHED", now);
        long urgentDeadlineCount = driveDraftRepository.countByStatusAndApplicationDeadlineBetween("PUBLISHED", now, now.plusHours(48));

        StudentDashboardSummaryResponse.ActiveDrivesSummaryDto activeDrivesSummary =
            new StudentDashboardSummaryResponse.ActiveDrivesSummaryDto(
                eligibleDrivesCount,
                urgentDeadlineCount,
                "/drives"
            );

        // 4. Upcoming Schedules
        long upcomingCount = interviewAllocationRepository.countUpcomingSchedulesForStudent(student.getId(), now);
        List<InterviewAllocation> nextAllocations = interviewAllocationRepository.findNextUpcomingSchedulesForStudent(
            student.getId(), now, PageRequest.of(0, 1)
        );

        StudentDashboardSummaryResponse.NextInterviewDto nextInterview = null;
        if (!nextAllocations.isEmpty()) {
            InterviewAllocation alloc = nextAllocations.get(0);
            nextInterview = new StudentDashboardSummaryResponse.NextInterviewDto(
                alloc.getId(),
                alloc.getDrive().getCompany() != null ? alloc.getDrive().getCompany().getName() : "Campus Recruiter",
                alloc.getRound() != null ? alloc.getRound().getName() : "Interview Round",
                alloc.getStartTime(),
                alloc.getEndTime(),
                alloc.getRoom() != null ? alloc.getRoom().getName() : "TBD",
                alloc.getPanel() != null ? alloc.getPanel().getName() : "Placement Panel",
                "/schedules"
            );
        }

        StudentDashboardSummaryResponse.UpcomingScheduleSummaryDto upcomingScheduleSummary =
            new StudentDashboardSummaryResponse.UpcomingScheduleSummaryDto(
                upcomingCount,
                nextInterview,
                "/schedules"
            );

        // 5. Active Placement Offers
        long pendingOffersCount = placementOfferRepository.countByStudent_IdAndStatus(student.getId(), "ISSUED");
        long acceptedOffersCount = placementOfferRepository.countByStudent_IdAndStatus(student.getId(), "ACCEPTED");
        List<PlacementOffer> activeOffers = placementOfferRepository.findByStudent_IdAndStatusOrderByExpiresAtAsc(student.getId(), "ISSUED");

        LocalDateTime nextExpiry = activeOffers.isEmpty() ? null : activeOffers.get(0).getExpiresAt();
        boolean hasExpiringSoon = nextExpiry != null && nextExpiry.isBefore(now.plusHours(24));

        StudentDashboardSummaryResponse.OffersSummaryDto offersSummary =
            new StudentDashboardSummaryResponse.OffersSummaryDto(
                pendingOffersCount,
                acceptedOffersCount,
                hasExpiringSoon,
                nextExpiry,
                "/offers"
            );

        return new StudentDashboardSummaryResponse(
            profileSummary,
            academicSummary,
            activeDrivesSummary,
            upcomingScheduleSummary,
            offersSummary
        );
    }

    public TpoDashboardSummaryResponse getTpoDashboardSummary() {
        // 1. Account Approvals Queue
        long pendingApprovals = userRepository.countByRole_NameAndAccountState("STUDENT", "PENDING_APPROVAL");
        String approvalsLabel = pendingApprovals == 0
            ? "All student registrations reviewed"
            : "Review " + pendingApprovals + " pending student account" + (pendingApprovals > 1 ? "s" : "");

        TpoDashboardSummaryResponse.AccountApprovalsSummaryDto accountApprovals =
            new TpoDashboardSummaryResponse.AccountApprovalsSummaryDto(
                pendingApprovals,
                approvalsLabel,
                "/admin/students?state=pending"
            );

        // 2. Academic Verification Queue
        long pendingVerifications = academicRecordRepository.countByStatus(AcademicVerificationStatus.PENDING_VERIFICATION);
        long pendingCorrections = academicCorrectionRequestRepository.countByStatus(AcademicCorrectionStatus.PENDING);
        long totalAcademicPending = pendingVerifications + pendingCorrections;
        String academicLabel = totalAcademicPending == 0
            ? "Academic verification queue clear"
            : "Review " + totalAcademicPending + " pending academic submission" + (totalAcademicPending > 1 ? "s" : "");

        TpoDashboardSummaryResponse.AcademicReviewsSummaryDto academicReviews =
            new TpoDashboardSummaryResponse.AcademicReviewsSummaryDto(
                pendingVerifications,
                pendingCorrections,
                totalAcademicPending,
                academicLabel,
                "/admin/academics?status=SUBMITTED"
            );

        // 3. Drive Drafts & Active Drives
        long activePublishedDrives = driveDraftRepository.countByStatus("PUBLISHED");
        long draftsCount = driveDraftRepository.countByStatus("DRAFT");
        long completedCount = driveDraftRepository.countByStatus("COMPLETED");
        String drivesLabel = draftsCount > 0
            ? draftsCount + " draft drive" + (draftsCount > 1 ? "s" : "") + " awaiting publication"
            : (activePublishedDrives > 0
                ? activePublishedDrives + " active drive" + (activePublishedDrives > 1 ? "s" : "") + " in progress"
                : "Manage campus placement drives");

        TpoDashboardSummaryResponse.DrivesSummaryDto drives =
            new TpoDashboardSummaryResponse.DrivesSummaryDto(
                activePublishedDrives,
                draftsCount,
                completedCount,
                drivesLabel,
                "/tpo/drive-drafts"
            );

        // 4. Reliability Queue (Failed-Work)
        long openReliabilityIssues = schedulingReconciliationIssueRepository.countByStatus("OPEN");
        String reliabilityLabel = openReliabilityIssues == 0
            ? "Zero operational scheduling issues"
            : "Resolve " + openReliabilityIssues + " operational scheduling issue" + (openReliabilityIssues > 1 ? "s" : "");

        TpoDashboardSummaryResponse.ReliabilitySummaryDto reliability =
            new TpoDashboardSummaryResponse.ReliabilitySummaryDto(
                openReliabilityIssues,
                openReliabilityIssues > 0,
                reliabilityLabel,
                "/tpo/failed-work?status=OPEN"
            );

        // 5. Offers & Decisions
        long pendingDecisions = placementOfferRepository.countByStatus("ISSUED");
        long acceptedOffers = placementOfferRepository.countByStatus("ACCEPTED");
        long withdrawnOffers = placementOfferRepository.countByStatus("WITHDRAWN");
        String offersLabel = pendingDecisions == 0
            ? (acceptedOffers > 0 ? acceptedOffers + " placement offer" + (acceptedOffers > 1 ? "s" : "") + " accepted" : "All candidate offers decided")
            : pendingDecisions + " active offer" + (pendingDecisions > 1 ? "s" : "") + " awaiting candidate decision";

        TpoDashboardSummaryResponse.OffersSummaryDto offers =
            new TpoDashboardSummaryResponse.OffersSummaryDto(
                pendingDecisions,
                acceptedOffers,
                withdrawnOffers,
                offersLabel,
                "/tpo/offers?status=ISSUED"
            );

        // 6. Placement-Day Operations
        long activeSessions = interviewSessionRepository.countByStateIn(List.of("SCHEDULED", "CHECKED_IN", "WAITING", "IN_PROGRESS"));
        long completedSessions = interviewSessionRepository.countByState("COMPLETED");
        String opsLabel = activeSessions == 0
            ? (completedSessions > 0 ? completedSessions + " interview" + (completedSessions > 1 ? "s" : "") + " completed today" : "No active placement-day interviews")
            : activeSessions + " interview session" + (activeSessions > 1 ? "s" : "") + " active today";

        TpoDashboardSummaryResponse.OperationsSummaryDto operations =
            new TpoDashboardSummaryResponse.OperationsSummaryDto(
                activeSessions,
                completedSessions,
                opsLabel,
                "/tpo/placement-day"
            );

        return new TpoDashboardSummaryResponse(
            accountApprovals,
            academicReviews,
            drives,
            reliability,
            offers,
            operations
        );
    }
}
