package com.placementdesk.placementdesk_backend.identity.controller;

import com.placementdesk.placementdesk_backend.identity.dto.AccountStateChangeRequest;
import com.placementdesk.placementdesk_backend.identity.dto.AccountStateChangeResponse;
import com.placementdesk.placementdesk_backend.identity.dto.StudentAccountSummary;
import com.placementdesk.placementdesk_backend.identity.service.TpoAccountAdminService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.placementdesk.placementdesk_backend.identity.dto.TpoStudentDetailResponse;

@RestController
@RequestMapping("/api/admin/students")
public class TpoStudentAdminController {

    private final TpoAccountAdminService accountAdminService;

    public TpoStudentAdminController(
        TpoAccountAdminService accountAdminService) {
        this.accountAdminService = accountAdminService;
    }

    @GetMapping
    public Page<StudentAccountSummary> listStudents(
        @RequestParam(required = false) String state,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {

        return accountAdminService.listStudents(state, page, size);
    }

    @GetMapping("/{studentId}/profile")
    public TpoStudentDetailResponse getStudentDetails(
        @PathVariable Long studentId,
        @RequestParam(defaultValue = "0") int resumePage,
        @RequestParam(defaultValue = "20") int resumeSize,
        Authentication authentication
    ) {
        return accountAdminService.getStudentDetails(
            studentId,
            authentication.getName(),
            resumePage,
            resumeSize
        );
    }

    @PostMapping("/{studentId}/approve")
    @ResponseStatus(HttpStatus.OK)
    public AccountStateChangeResponse approveStudent(
        @PathVariable Long studentId,
        @Valid @RequestBody AccountStateChangeRequest request,
        Authentication authentication) {

        return accountAdminService.approve(
            studentId,
            authentication.getName(),
            request.reason()
        );
    }

    @PostMapping("/{studentId}/deactivate")
    @ResponseStatus(HttpStatus.OK)
    public AccountStateChangeResponse deactivateStudent(
        @PathVariable Long studentId,
        @Valid @RequestBody AccountStateChangeRequest request,
        Authentication authentication) {

        return accountAdminService.deactivate(
            studentId,
            authentication.getName(),
            request.reason()
        );
    }

    @PostMapping("/{studentId}/reactivate")
    @ResponseStatus(HttpStatus.OK)
    public AccountStateChangeResponse reactivateStudent(
        @PathVariable Long studentId,
        @Valid @RequestBody AccountStateChangeRequest request,
        Authentication authentication) {

        return accountAdminService.reactivate(
            studentId,
            authentication.getName(),
            request.reason()
        );
    }
}
