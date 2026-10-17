package com.placementdesk.placementdesk_backend.notification.controller;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.notification.dto.AnnouncementResponse;
import com.placementdesk.placementdesk_backend.notification.dto.CreateAnnouncementRequest;
import com.placementdesk.placementdesk_backend.notification.service.NotificationAndAnnouncementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tpo/announcements")
@PreAuthorize("hasRole('TPO')")
public class TpoAnnouncementController {

    private final NotificationAndAnnouncementService service;

    public TpoAnnouncementController(NotificationAndAnnouncementService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AnnouncementResponse> createAnnouncement(
        @Valid @RequestBody CreateAnnouncementRequest request,
        org.springframework.security.core.Authentication authentication
    ) {
        AnnouncementResponse response = service.createAnnouncementByEmail(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @org.springframework.web.bind.annotation.GetMapping
    public org.springframework.data.domain.Page<AnnouncementResponse> getAnnouncements(
        @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
        @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size
    ) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(
            Math.max(page, 0),
            Math.min(Math.max(size, 1), 50)
        );
        return service.getTpoAnnouncements(pageable);
    }
}
