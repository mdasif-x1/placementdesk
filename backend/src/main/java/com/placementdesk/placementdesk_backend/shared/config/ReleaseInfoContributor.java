package com.placementdesk.placementdesk_backend.shared.config;

import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * T58 Demo Change: Exposes structured operational release metadata
 * via Spring Boot Actuator's /actuator/info endpoint.
 *
 * This provides immediate deployment and rollback verification visibility
 * without leaking sensitive environment variables or secrets.
 */
@Component
public class ReleaseInfoContributor implements InfoContributor {

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("app", Map.of(
            "name", "placementdesk-backend",
            "version", "0.1.0-RC1",
            "description", "PlacementDesk Placement Management Platform",
            "status", "RUNNING"
        ));
    }
}
