package com.placementdesk.placementdesk_backend.offer.controller;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.dto.IssueOfferRequest;
import com.placementdesk.placementdesk_backend.offer.dto.OfferHistoryResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.ReviseOfferRequest;
import com.placementdesk.placementdesk_backend.offer.dto.SelectedCandidateResponse;
import com.placementdesk.placementdesk_backend.offer.dto.WithdrawOfferRequest;
import com.placementdesk.placementdesk_backend.offer.service.OfferService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller for TPO offer issuance, revisions, and management (T45 & T46).
 */
@RestController
@RequestMapping("/api/tpo/offers")
@PreAuthorize("hasRole('TPO')")
@RequiredArgsConstructor
public class TpoOfferController {

    private final OfferService offerService;
    private final UserRepository userRepository;

    @GetMapping("/drives/{driveId}/selected-candidates")
    public ResponseEntity<List<SelectedCandidateResponse>> getSelectedCandidates(@PathVariable Long driveId) {
        return ResponseEntity.ok(offerService.getSelectedCandidates(driveId));
    }

    @PostMapping
    public ResponseEntity<OfferResponse> issueOffer(
        @Valid @RequestBody IssueOfferRequest request,
        Principal principal
    ) {
        User tpo = getAuthenticatedUser(principal);
        OfferResponse response = offerService.issueOffer(request, tpo.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}/revise")
    public ResponseEntity<OfferResponse> reviseOffer(
        @PathVariable Long id,
        @Valid @RequestBody ReviseOfferRequest request,
        Principal principal
    ) {
        User tpo = getAuthenticatedUser(principal);
        OfferResponse response = offerService.reviseOffer(id, request, tpo.getId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<OfferResponse> withdrawOffer(
        @PathVariable Long id,
        @Valid @RequestBody WithdrawOfferRequest request,
        Principal principal
    ) {
        User tpo = getAuthenticatedUser(principal);
        OfferResponse response = offerService.withdrawOffer(id, request, tpo.getId());
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<Page<OfferResponse>> getOffers(
        @RequestParam(required = false) Long driveId,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);
        return ResponseEntity.ok(offerService.getOffersForTpo(driveId, status, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OfferResponse> getOffer(@PathVariable Long id) {
        return ResponseEntity.ok(offerService.getOfferByIdForTpo(id));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<OfferHistoryResponse>> getOfferHistory(@PathVariable Long id) {
        return ResponseEntity.ok(offerService.getOfferHistory(id));
    }

    private User getAuthenticatedUser(Principal principal) {
        String email = principal != null ? principal.getName() : null;
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found: " + email));
    }
}
