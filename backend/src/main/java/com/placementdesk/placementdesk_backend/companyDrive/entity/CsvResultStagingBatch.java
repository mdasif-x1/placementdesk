package com.placementdesk.placementdesk_backend.companyDrive.entity;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "csv_result_staging_batches")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class CsvResultStagingBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private DriveRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by_user_id", nullable = false)
    private User uploadedBy;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "total_rows", nullable = false)
    private int totalRows = 0;

    @Column(name = "valid_rows", nullable = false)
    private int validRows = 0;

    @Column(name = "invalid_rows", nullable = false)
    private int invalidRows = 0;

    public static final String STATUS_UPLOADED = "UPLOADED";
    public static final String STATUS_VALIDATED_WITH_ERRORS = "VALIDATED_WITH_ERRORS";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_PUBLISHED = "PUBLISHED";

    @jakarta.persistence.Version
    @Column(name = "version", nullable = false)
    private Integer version = 0;

    @Column(nullable = false, length = 30)
    private String status = STATUS_UPLOADED; // UPLOADED, VALIDATED_WITH_ERRORS, READY, EXPIRED, PUBLISHED

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "batch", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("rowIndex ASC")
    private List<CsvResultStagingRow> rows = new ArrayList<>();

    public CsvResultStagingBatch(
        DriveRound round,
        User uploadedBy,
        String originalFilename
    ) {
        this.round = round;
        this.uploadedBy = uploadedBy;
        this.originalFilename = originalFilename;
        this.status = STATUS_UPLOADED;
    }

    public void addRow(CsvResultStagingRow row) {
        rows.add(row);
        row.setBatch(this);
    }
}
