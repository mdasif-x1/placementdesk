package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.dto.AnnouncementResponse;
import com.placementdesk.placementdesk_backend.notification.dto.CreateAnnouncementRequest;
import com.placementdesk.placementdesk_backend.notification.dto.NotificationResponse;
import com.placementdesk.placementdesk_backend.notification.entity.Announcement;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.AnnouncementRepository;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class NotificationAndAnnouncementService {

    private static final Logger log = LoggerFactory.getLogger(NotificationAndAnnouncementService.class);

    private final AnnouncementRepository announcementRepository;
    private final InAppNotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository profileRepository;
    private final DriveDraftRepository driveRepository;
    private final DriveApplicationRepository applicationRepository;
    private final JobQueueService jobQueueService;
    private final ObjectMapper objectMapper;

    public NotificationAndAnnouncementService(
        AnnouncementRepository announcementRepository,
        InAppNotificationRepository notificationRepository,
        UserRepository userRepository,
        StudentProfileRepository profileRepository,
        DriveDraftRepository driveRepository,
        DriveApplicationRepository applicationRepository,
        JobQueueService jobQueueService,
        ObjectMapper objectMapper
    ) {
        this.announcementRepository = announcementRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.driveRepository = driveRepository;
        this.applicationRepository = applicationRepository;
        this.jobQueueService = jobQueueService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AnnouncementResponse createAnnouncement(CreateAnnouncementRequest request, Long tpoUserId) {
        User tpo = userRepository.findById(tpoUserId)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found"));

        String audience = request.targetAudience().trim().toUpperCase();
        if (!Set.of("ALL", "BRANCH", "BATCH", "DRIVE").contains(audience)) {
            throw new IllegalArgumentException("Invalid target audience: " + audience);
        }

        DriveDraft targetDrive = null;
        if ("DRIVE".equals(audience)) {
            if (request.targetDriveId() == null) {
                throw new IllegalArgumentException("targetDriveId is required when audience is DRIVE");
            }
            targetDrive = driveRepository.findById(request.targetDriveId())
                .orElseThrow(() -> new IllegalArgumentException("Drive not found: " + request.targetDriveId()));
        }

        Announcement announcement = new Announcement(
            request.title(),
            request.message(),
            audience,
            tpo
        );
        announcement.setTargetBranch(request.targetBranch());
        announcement.setTargetBatch(request.targetBatch());
        announcement.setTargetDrive(targetDrive);

        Announcement saved = announcementRepository.save(announcement);

        // Find recipient users based on audience
        List<User> targetRecipients = resolveAudienceRecipients(audience, request.targetBranch(), request.targetBatch(), targetDrive);

        for (User student : targetRecipients) {
            InAppNotification notif = new InAppNotification(
                student,
                saved.getTitle(),
                saved.getMessage(),
                "ANNOUNCEMENT"
            );
            notif.setAnnouncement(saved);
            notif.setStatus("ACCEPTED");
            notificationRepository.save(notif);

            if (request.sendCompanionEmail() && student.getEmail() != null) {
                try {
                    String payload = objectMapper.writeValueAsString(Map.of(
                        "to", student.getEmail(),
                        "subject", "Announcement: " + saved.getTitle(),
                        "body", saved.getMessage()
                    ));
                    jobQueueService.enqueueAfterCommit("EMAIL", payload, Instant.now());
                } catch (Exception ex) {
                    log.error("Failed to enqueue companion email for announcement {}: {}", saved.getId(), ex.getMessage());
                }
            }
        }

        return AnnouncementResponse.fromEntity(saved);
    }

    private List<User> resolveAudienceRecipients(String audience, String branch, String batch, DriveDraft drive) {
        List<User> allStudents = userRepository.findAll().stream()
            .filter(u -> u.getRole() != null && isStudentRole(u.getRole().getName()))
            .toList();

        if ("ALL".equals(audience)) {
            return allStudents;
        }

        List<User> result = new ArrayList<>();
        if ("DRIVE".equals(audience) && drive != null) {
            List<DriveApplication> applications = applicationRepository.findByDrive_IdAndStatusNot(drive.getId(), "WITHDRAWN");
            Set<Long> applicantUserIds = new HashSet<>();
            for (DriveApplication app : applications) {
                if (app.getStudent() != null) {
                    applicantUserIds.add(app.getStudent().getId());
                }
            }
            for (User u : allStudents) {
                if (applicantUserIds.contains(u.getId())) {
                    result.add(u);
                }
            }
            return result;
        }

        for (User student : allStudents) {
            StudentProfile profile = profileRepository.findByUser_Id(student.getId()).orElse(null);
            if (profile == null) {
                continue;
            }

            if ("BRANCH".equals(audience) && branch != null && branch.equalsIgnoreCase(profile.getBranch())) {
                result.add(student);
            } else if ("BATCH".equals(audience) && batch != null && batch.equalsIgnoreCase(profile.getBatch())) {
                result.add(student);
            }
        }
        return result;
    }

    private boolean isStudentRole(String roleName) {
        if (roleName == null) {
            return false;
        }
        return "STUDENT".equalsIgnoreCase(roleName) || "ROLE_STUDENT".equalsIgnoreCase(roleName);
    }

    @Transactional(readOnly = true)
    public Page<AnnouncementResponse> getAnnouncementsForStudent(Long studentUserId, Pageable pageable) {
        StudentProfile profile = profileRepository.findByUser_Id(studentUserId).orElse(null);
        String branch = profile != null ? profile.getBranch() : null;
        String batch = profile != null ? profile.getBatch() : null;

        return announcementRepository.findAnnouncementsForStudent(studentUserId, branch, batch, pageable)
            .map(AnnouncementResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public Page<AnnouncementResponse> getTpoAnnouncements(Pageable pageable) {
        return announcementRepository.findAllByOrderByCreatedAtDesc(pageable)
            .map(AnnouncementResponse::fromEntity);
    }

    @Transactional
    public Page<NotificationResponse> getStudentNotifications(Long studentUserId, Pageable pageable) {
        // Automatically transition ACCEPTED notifications to DELIVERED for this recipient
        notificationRepository.markDeliveredForRecipient(studentUserId, Instant.now());
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(studentUserId, pageable)
            .map(NotificationResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public long getUnreadNotificationCount(Long studentUserId) {
        return notificationRepository.countByRecipientIdAndStatusIn(studentUserId, List.of("ACCEPTED", "DELIVERED"));
    }

    @Transactional
    public void markNotificationAsRead(Long notificationId, Long studentUserId) {
        int updated = notificationRepository.markAsRead(notificationId, studentUserId, Instant.now());
        if (updated == 0) {
            InAppNotification notif = notificationRepository.findById(notificationId).orElse(null);
            if (notif == null) {
                throw new IllegalArgumentException("Notification not found: " + notificationId);
            }
            if (!notif.getRecipient().getId().equals(studentUserId)) {
                throw new AccessDeniedException("Cannot modify notification belonging to another user");
            }
        }
    }

    @Transactional
    public void markNotificationAsAcknowledged(Long notificationId, Long studentUserId) {
        int updated = notificationRepository.markAsAcknowledged(notificationId, studentUserId, Instant.now());
        if (updated == 0) {
            InAppNotification notif = notificationRepository.findById(notificationId).orElse(null);
            if (notif == null) {
                throw new IllegalArgumentException("Notification not found: " + notificationId);
            }
            if (!notif.getRecipient().getId().equals(studentUserId)) {
                throw new AccessDeniedException("Cannot modify notification belonging to another user");
            }
        }
    }

    @Transactional
    public AnnouncementResponse createAnnouncementByEmail(CreateAnnouncementRequest request, String email) {
        User tpo = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("TPO user not found: " + email));
        return createAnnouncement(request, tpo.getId());
    }

    @Transactional
    public Page<NotificationResponse> getStudentNotificationsByEmail(String email, Pageable pageable) {
        User student = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + email));
        return getStudentNotifications(student.getId(), pageable);
    }

    @Transactional(readOnly = true)
    public long getUnreadNotificationCountByEmail(String email) {
        User student = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + email));
        return getUnreadNotificationCount(student.getId());
    }

    @Transactional(readOnly = true)
    public Page<AnnouncementResponse> getAnnouncementsForStudentByEmail(String email, Pageable pageable) {
        User student = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + email));
        return getAnnouncementsForStudent(student.getId(), pageable);
    }

    @Transactional
    public void markNotificationAsReadByEmail(Long notificationId, String email) {
        User student = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + email));
        markNotificationAsRead(notificationId, student.getId());
    }

    @Transactional
    public void markNotificationAsAcknowledgedByEmail(Long notificationId, String email) {
        User student = userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Student user not found: " + email));
        markNotificationAsAcknowledged(notificationId, student.getId());
    }
}
