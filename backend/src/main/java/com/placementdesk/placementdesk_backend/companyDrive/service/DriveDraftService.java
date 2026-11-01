package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftSaveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DriveDraftService {

    private static final String DRAFT_STATUS = "DRAFT";
    private static final String BRANCH_SEPARATOR = "\n";

    private final DriveDraftRepository driveDraftRepository;
    private final CompanyRepository companyRepository;

    public DriveDraftService(
        DriveDraftRepository driveDraftRepository,
        CompanyRepository companyRepository
    ) {
        this.driveDraftRepository = driveDraftRepository;
        this.companyRepository = companyRepository;
    }

    @Transactional
    public DriveDraftResponse createDraft(DriveDraftSaveRequest request) {
        validateRequest(request);

        Company company = findCompany(request.companyId());
        DriveDraft draft = new DriveDraft();
        draft.setCompany(company);

        applyRequest(draft, request);

        return toResponse(driveDraftRepository.save(draft));
    }

    @Transactional
    public DriveDraftResponse updateDraft(
        Long draftId,
        DriveDraftSaveRequest request
    ) {
        validateRequest(request);

        DriveDraft draft = findDraft(draftId);
        Company company = findCompany(request.companyId());

        draft.setCompany(company);
        applyRequest(draft, request);

        return toResponse(driveDraftRepository.save(draft));
    }

    @Transactional(readOnly = true)
    public DriveDraftResponse getDraft(Long draftId) {
        return toResponse(findDraft(draftId));
    }

    @Transactional(readOnly = true)
    public Page<DriveDraftResponse> listDrafts(
        Long companyId,
        String search,
        Pageable pageable
    ) {
        if (pageable == null) {
            throw new IllegalArgumentException("Page request is required");
        }

        String normalizedSearch =
            search == null || search.isBlank() ? null : search.trim();

        return driveDraftRepository
            .findDrafts(companyId, normalizedSearch, pageable)
            .map(this::toResponse);
    }

    private void validateRequest(DriveDraftSaveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Drive draft data is required");
        }

        validatePackage(request.packageLpa());
        validateCgpa(request.minimumCgpa());
        validateBacklogs(request.maximumBacklogs());
        validateDeadline(request.applicationDeadline());
        validateAttachmentUrl(request.attachmentUrl());
        validateBranches(request.eligibleBranches());
    }

    private void validatePackage(BigDecimal packageLpa) {
        if (packageLpa != null && packageLpa.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                "Package amount cannot be negative"
            );
        }
    }

    private void validateCgpa(BigDecimal minimumCgpa) {
        if (minimumCgpa == null) {
            return;
        }

        if (minimumCgpa.compareTo(BigDecimal.ZERO) < 0
            || minimumCgpa.compareTo(BigDecimal.TEN) > 0) {
            throw new IllegalArgumentException(
                "Minimum CGPA must be between 0 and 10"
            );
        }
    }

    private void validateBacklogs(Integer maximumBacklogs) {
        if (maximumBacklogs != null && maximumBacklogs < 0) {
            throw new IllegalArgumentException(
                "Maximum backlogs cannot be negative"
            );
        }
    }

    private void validateDeadline(LocalDateTime deadline) {
        if (deadline != null && !deadline.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                "Application deadline must be in the future"
            );
        }
    }

    private void validateAttachmentUrl(String value) {
        if (value == null || value.isBlank()) {
            return;
        }

        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme();

            boolean validScheme =
                "http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme);

            if (!validScheme || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                "Attachment URL must be a valid HTTP or HTTPS URL"
            );
        }
    }

    private void validateBranches(List<String> branches) {
        if (branches == null) {
            return;
        }

        boolean hasInvalidBranch = branches.stream()
            .anyMatch(branch ->
                branch == null
                    || branch.isBlank()
                    || branch.contains("\n")
                    || branch.contains("\r")
            );

        if (hasInvalidBranch) {
            throw new IllegalArgumentException(
                "Each eligible branch must be a non-empty single line"
            );
        }
    }

    private void applyRequest(
        DriveDraft draft,
        DriveDraftSaveRequest request
    ) {
        draft.setTitle(blankToNull(request.title()));
        draft.setRole(blankToNull(request.role()));
        draft.setLocation(blankToNull(request.location()));
        draft.setPackageLpa(request.packageLpa());
        draft.setEligibleBatch(blankToNull(request.eligibleBatch()));
        draft.setEligibleBranches(
            branchesToText(request.eligibleBranches())
        );
        draft.setMinimumCgpa(request.minimumCgpa());
        draft.setMaximumBacklogs(request.maximumBacklogs());
        draft.setApplicationDeadline(request.applicationDeadline());
        draft.setDescription(sanitizeDescription(request.description()));
        draft.setAttachmentUrl(blankToNull(request.attachmentUrl()));
        draft.setStatus(DRAFT_STATUS);
    }

    private String sanitizeDescription(String description) {
        String normalized = blankToNull(description);

        if (normalized == null) {
            return null;
        }

        boolean containsHtmlTag =
            normalized.matches("(?s).*<\\s*/?\\s*[A-Za-z][^>]*>.*");

        if (containsHtmlTag) {
            throw new IllegalArgumentException(
                "Description must be plain text; HTML tags are not allowed"
            );
        }

        boolean containsUnsupportedControlCharacter =
            normalized.chars().anyMatch(character ->
                Character.isISOControl(character)
                    && character != '\n'
                    && character != '\r'
                    && character != '\t'
            );

        if (containsUnsupportedControlCharacter) {
            throw new IllegalArgumentException(
                "Description contains unsupported characters"
            );
        }

        return normalized;
    }

    private String branchesToText(List<String> branches) {
        if (branches == null || branches.isEmpty()) {
            return null;
        }

        List<String> normalizedBranches = branches.stream()
            .map(String::trim)
            .filter(branch -> !branch.isEmpty())
            .distinct()
            .toList();

        return normalizedBranches.isEmpty()
            ? null
            : String.join(BRANCH_SEPARATOR, normalizedBranches);
    }

    private List<String> textToBranches(String branches) {
        if (branches == null || branches.isBlank()) {
            return List.of();
        }

        return List.of(branches.split("\\R"));
    }

    private Company findCompany(Long companyId) {
        return companyRepository.findById(companyId)
            .orElseThrow(() ->
                new IllegalArgumentException("Company not found")
            );
    }

    private DriveDraft findDraft(Long draftId) {
        return driveDraftRepository
            .findByIdAndStatus(draftId, DRAFT_STATUS)
            .orElseThrow(() ->
                new IllegalArgumentException("Drive draft not found")
            );
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private DriveDraftResponse toResponse(DriveDraft draft) {
        return new DriveDraftResponse(
            draft.getId(),
            draft.getCompany().getId(),
            draft.getCompany().getName(),
            draft.getTitle(),
            draft.getRole(),
            draft.getLocation(),
            draft.getPackageLpa(),
            draft.getEligibleBatch(),
            textToBranches(draft.getEligibleBranches()),
            draft.getMinimumCgpa(),
            draft.getMaximumBacklogs(),
            draft.getApplicationDeadline(),
            draft.getDescription(),
            draft.getAttachmentUrl(),
            draft.getStatus(),
            draft.getCreatedAt(),
            draft.getUpdatedAt()
        );
    }
}
