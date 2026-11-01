package com.placementdesk.placementdesk_backend.companyDrive.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "csv_result_staging_rows")
@Getter
@Setter
@NoArgsConstructor
public class CsvResultStagingRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private CsvResultStagingBatch batch;

    @Column(name = "row_index", nullable = false)
    private int rowIndex;

    @Column(name = "parsed_application_id")
    private Long parsedApplicationId;

    @Column(name = "parsed_student_roll", length = 50)
    private String parsedStudentRoll;

    @Column(name = "parsed_status", length = 30)
    private String parsedStatus;

    @Column(name = "parsed_note", columnDefinition = "TEXT")
    private String parsedNote;

    @Column(nullable = false)
    private boolean valid = true;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public CsvResultStagingRow(
        int rowIndex,
        Long parsedApplicationId,
        String parsedStudentRoll,
        String parsedStatus,
        String parsedNote,
        boolean valid,
        String errorMessage
    ) {
        this.rowIndex = rowIndex;
        this.parsedApplicationId = parsedApplicationId;
        this.parsedStudentRoll = parsedStudentRoll;
        this.parsedStatus = parsedStatus;
        this.parsedNote = parsedNote;
        this.valid = valid;
        this.errorMessage = errorMessage;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
