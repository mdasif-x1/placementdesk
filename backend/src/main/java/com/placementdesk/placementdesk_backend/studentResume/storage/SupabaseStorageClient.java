package com.placementdesk.placementdesk_backend.studentResume.storage;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.placementdesk.placementdesk_backend.studentResume.config.SupabaseStorageProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;

@Component
public class SupabaseStorageClient {

    private final SupabaseStorageProperties properties;
    private final RestClient restClient;

    public SupabaseStorageClient(
        SupabaseStorageProperties properties
    ) {
        this.properties = properties;
        this.restClient = RestClient.builder()
            .baseUrl(cleanBaseUrl(properties.getUrl()))
            .build();
    }

    public void uploadPdf(String storageKey, byte[] fileBytes) {
        restClient.post()
            .uri(buildObjectUri(null, storageKey))
            .headers(this::addServerCredentials)
            .header("x-upsert", "false")
            .contentType(MediaType.APPLICATION_PDF)
            .body(fileBytes)
            .retrieve()
            .toBodilessEntity();
    }

    public String createSignedDownloadUrl(String storageKey) {
        SignedUrlResponse response = restClient.post()
            .uri(buildObjectUri("sign", storageKey))
            .headers(this::addServerCredentials)
            .contentType(MediaType.APPLICATION_JSON)
            .body(new SignedUrlRequest(properties.getSignedUrlTtlSeconds()))
            .retrieve()
            .body(SignedUrlResponse.class);

        if (response == null
            || response.signedUrl() == null
            || response.signedUrl().isBlank()) {
            throw new IllegalStateException(
                "Supabase did not return a signed download URL"
            );
        }

        String signedUrl = response.signedUrl();

        if (signedUrl.startsWith("https://")
            || signedUrl.startsWith("http://")) {
            return signedUrl;
        }

        String storagePath = signedUrl.startsWith("/")
            ? signedUrl
            : "/" + signedUrl;

        if (!storagePath.startsWith("/storage/v1/")) {
            storagePath = "/storage/v1" + storagePath;
        }

        return cleanBaseUrl(properties.getUrl()) + storagePath;
    }

    private URI buildObjectUri(String action, String storageKey) {
        String baseUrl = cleanBaseUrl(properties.getUrl());
        String encodedBucket = UriUtils.encodePathSegment(
            properties.getBucket(),
            StandardCharsets.UTF_8
        );
        String encodedStorageKey = UriUtils.encodePath(
            storageKey,
            StandardCharsets.UTF_8
        );

        String actionPath = action == null ? "" : "/" + action;
        String uri = baseUrl
            + "/storage/v1/object"
            + actionPath
            + "/"
            + encodedBucket
            + "/"
            + encodedStorageKey;

        return URI.create(uri);
    }

    private void addServerCredentials(HttpHeaders headers) {
        String serverKey = properties.getServiceRoleKey();

        headers.set("apikey", serverKey);
        headers.setBearerAuth(serverKey);
    }

    private String cleanBaseUrl(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.trim();
        while (cleaned.endsWith("/")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        if (cleaned.endsWith("/rest/v1")) {
            cleaned = cleaned.substring(0, cleaned.length() - "/rest/v1".length());
        }
        while (cleaned.endsWith("/")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return cleaned;
    }

    private record SignedUrlRequest(long expiresIn) {
    }

    private record SignedUrlResponse(
        @JsonProperty("signedURL") String signedUrl
    ) {
    }
}
