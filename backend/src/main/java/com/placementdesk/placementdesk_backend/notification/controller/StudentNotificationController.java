package com.placementdesk.placementdesk_backend.notification.controller;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.notification.dto.AnnouncementResponse;
import com.placementdesk.placementdesk_backend.notification.dto.NotificationResponse;
import com.placementdesk.placementdesk_backend.notification.service.NotificationAndAnnouncementService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasRole('STUDENT')")
public class StudentNotificationController {

    private final NotificationAndAnnouncementService service;

    public StudentNotificationController(NotificationAndAnnouncementService service) {
        this.service = service;
    }

    @GetMapping
    public Page<NotificationResponse> getMyNotifications(
        org.springframework.security.core.Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        return service.getStudentNotificationsByEmail(authentication.getName(), pageable);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> getUnreadCount(org.springframework.security.core.Authentication authentication) {
        long count = service.getUnreadNotificationCountByEmail(authentication.getName());
        return Map.of("unreadCount", count);
    }

    @GetMapping("/announcements")
    public Page<AnnouncementResponse> getMyAnnouncements(
        org.springframework.security.core.Authentication authentication,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        return service.getAnnouncementsForStudentByEmail(authentication.getName(), pageable);
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(
        @PathVariable Long id,
        org.springframework.security.core.Authentication authentication
    ) {
        service.markNotificationAsReadByEmail(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/acknowledge")
    public ResponseEntity<Void> markAsAcknowledged(
        @PathVariable Long id,
        org.springframework.security.core.Authentication authentication
    ) {
        service.markNotificationAsAcknowledgedByEmail(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
