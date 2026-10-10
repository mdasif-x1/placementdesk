package com.placementdesk.placementdesk_backend.identity.controller;

import com.placementdesk.placementdesk_backend.identity.dto.PasswordResetConfirmRequest;
import com.placementdesk.placementdesk_backend.identity.dto.PasswordResetRequest;
import com.placementdesk.placementdesk_backend.identity.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(
        PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/request")
    public ResponseEntity<Map<String, String>> requestReset(
        @Valid @RequestBody PasswordResetRequest request) {

        passwordResetService.requestPasswordReset(
            request.email()
        );

        return ResponseEntity.ok(
            Map.of(
                "message",
                "If the account exists, a reset email will be sent."
            )
        );
    }

    @PostMapping("/confirm")
    public ResponseEntity<Map<String, String>> confirmReset(
        @Valid @RequestBody PasswordResetConfirmRequest request) {

        passwordResetService.confirmPasswordReset(request);

        return ResponseEntity.ok(
            Map.of(
                "message",
                "Password reset successfully"
            )
        );
    }
}
