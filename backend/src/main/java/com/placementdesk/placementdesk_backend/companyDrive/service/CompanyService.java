package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CompanyResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CompanySaveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;

@Service
public class CompanyService {

    private final CompanyRepository companyRepository;

    public CompanyService(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    @Transactional
    public CompanyResponse createCompany(CompanySaveRequest request) {
        String name = request.name().trim();

        if (companyRepository.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException(
                "A company with this name already exists"
            );
        }

        Company company = new Company();
        applyRequest(company, request);

        return toResponse(companyRepository.save(company));
    }

    @Transactional(readOnly = true)
    public Page<CompanyResponse> listCompanies(Pageable pageable) {
        return companyRepository.findAll(pageable)
            .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public CompanyResponse getCompany(Long companyId) {
        return toResponse(findCompany(companyId));
    }

    @Transactional
    public CompanyResponse updateCompany(
        Long companyId,
        CompanySaveRequest request
    ) {
        Company company = findCompany(companyId);
        String name = request.name().trim();

        if (companyRepository.existsByNameIgnoreCaseAndIdNot(
            name,
            companyId
        )) {
            throw new IllegalArgumentException(
                "A company with this name already exists"
            );
        }

        applyRequest(company, request);

        return toResponse(companyRepository.save(company));
    }

    private Company findCompany(Long companyId) {
        return companyRepository.findById(companyId)
            .orElseThrow(() ->
                new IllegalArgumentException("Company not found")
            );
    }

    private void applyRequest(
        Company company,
        CompanySaveRequest request
    ) {
        company.setName(request.name().trim());
        company.setWebsite(normalizeWebsite(request.website()));
        company.setSector(blankToNull(request.sector()));
        company.setLocation(blankToNull(request.location()));
    }

    private String normalizeWebsite(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        try {
            URI uri = URI.create(normalized);
            String scheme = uri.getScheme();

            boolean validScheme =
                "http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme);

            if (!validScheme || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }

            return uri.toASCIIString();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                "Company website must be a valid HTTP or HTTPS URL"
            );
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private CompanyResponse toResponse(Company company) {
        return new CompanyResponse(
            company.getId(),
            company.getName(),
            company.getWebsite(),
            company.getSector(),
            company.getLocation(),
            company.getCreatedAt(),
            company.getUpdatedAt()
        );
    }
}
