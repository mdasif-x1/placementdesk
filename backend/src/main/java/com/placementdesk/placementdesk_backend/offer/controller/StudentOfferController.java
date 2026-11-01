package com.placementdesk.placementdesk_backend.offer.controller;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.dto.OfferHistoryResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponseRequest;
import com.placementdesk.placementdesk_backend.offer.service.OfferService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller for student offer viewing, acceptance, rejection, and deferral (T46).
 */
@RestController
@RequestMapping("/api/student/offers")
@PreAuthorize("hasRole('STUDENT')")
@RequiredArgsConstructor
public class StudentOfferController {

    private final OfferService offerService;
    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<List<OfferResponse>> getMyOffers(
        Principal principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        User student = getAuthenticatedUser(principal);
        return ResponseEntity.ok(offerService.getStudentOffers(student.getId(), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OfferResponse> getOffer(@PathVariable Long id, Principal principal) {
        User student = getAuthenticatedUser(principal);
        return ResponseEntity.ok(offerService.getOfferByIdForStudent(id, student.getId()));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<OfferHistoryResponse>> getOfferHistory(@PathVariable Long id, Principal principal) {
        User student = getAuthenticatedUser(principal);
        return ResponseEntity.ok(offerService.getOfferHistoryForStudent(id, student.getId()));
    }

    @PostMapping("/{id}/respond")
    public ResponseEntity<OfferResponse> respondToOffer(
        @PathVariable Long id,
        @Valid @RequestBody OfferResponseRequest request,
        Principal principal
    ) {
        User student = getAuthenticatedUser(principal);
        OfferResponse response = offerService.respondToOffer(id, request, student.getId());
        return ResponseEntity.ok(response);
    }

    private User getAuthenticatedUser(Principal principal) {
        String email = principal != null ? principal.getName() : null;
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found: " + email));
    }
}
