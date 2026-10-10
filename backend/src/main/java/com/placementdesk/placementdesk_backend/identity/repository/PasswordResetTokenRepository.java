package com.placementdesk.placementdesk_backend.identity.repository;

import com.placementdesk.placementdesk_backend.identity.entity.PasswordResetToken;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PasswordResetTokenRepository
    extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    void deleteByUserAndUsedAtIsNull(User user);
}
