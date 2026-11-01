package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CompanyResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CompanySaveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.service.CompanyService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tpo/companies")
@PreAuthorize("hasRole('TPO')")
public class TpoCompanyController {

    private final CompanyService companyService;

    public TpoCompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompanyResponse createCompany(
        @Valid @RequestBody CompanySaveRequest request
    ) {
        return companyService.createCompany(request);
    }

    @GetMapping
    public Page<CompanyResponse> listCompanies(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                "Page must be non-negative and size must be between 1 and 100"
            );
        }

        Pageable pageable = PageRequest.of(page, size);
        return companyService.listCompanies(pageable);
    }

    @GetMapping("/{companyId}")
    public CompanyResponse getCompany(
        @PathVariable Long companyId
    ) {
        return companyService.getCompany(companyId);
    }

    @PutMapping("/{companyId}")
    public CompanyResponse updateCompany(
        @PathVariable Long companyId,
        @Valid @RequestBody CompanySaveRequest request
    ) {
        return companyService.updateCompany(companyId, request);
    }
}
