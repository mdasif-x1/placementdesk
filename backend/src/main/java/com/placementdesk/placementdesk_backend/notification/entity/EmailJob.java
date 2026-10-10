package com.placementdesk.placementdesk_backend.notification.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "email_jobs",
    indexes = {
        @Index(
            name = "idx_email_jobs_status_next_attempt",
            columnList = "status,next_attempt_at"
        ),
        @Index(
            name = "idx_email_jobs_created_at",
            columnList = "created_at"
        )
    }
)
public class EmailJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_type", nullable = false, length = 50)
    private String jobType;

    @Column(nullable = false, length = 320)
    private String recipient;

    @Column(name = "encrypted_payload", nullable = false, columnDefinition = "TEXT")
    private String encryptedPayload;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EmailJob() {
    }

    public EmailJob(
        String jobType,
        String recipient,
        String encryptedPayload,
        Instant nextAttemptAt) {
        this.jobType = jobType;
        this.recipient = recipient;
        this.encryptedPayload = encryptedPayload;
        this.status = "PENDING";
        this.attempts = 0;
        this.nextAttemptAt = nextAttemptAt;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getJobType() {
        return jobType;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getEncryptedPayload() {
        return encryptedPayload;
    }

    public String getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void markProcessing() {
        this.status = "PROCESSING";
    }

    public void markSent() {
        this.status = "SENT";
        this.sentAt = Instant.now();
        this.lastError = null;
    }

    public void markFailed(
        String errorMessage,
        Instant retryAt) {
        this.status = "FAILED";
        this.attempts++;
        this.lastError = errorMessage;
        this.nextAttemptAt = retryAt;
    }
}
