CREATE TABLE drive_drafts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT NOT NULL,

    title VARCHAR(200) NULL,
    role VARCHAR(150) NULL,
    location VARCHAR(200) NULL,

    -- Informational package amount in LPA; never an eligibility criterion.
    package_lpa DECIMAL(8, 2) NULL,

    eligible_batch VARCHAR(20) NULL,
    eligible_branches TEXT NULL,
    minimum_cgpa DECIMAL(4, 2) NULL,
    maximum_backlogs INT NULL,
    application_deadline DATETIME NULL,

    description TEXT NULL,
    attachment_url VARCHAR(1000) NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT fk_drive_drafts_company
        FOREIGN KEY (company_id) REFERENCES companies(id),

    CONSTRAINT chk_drive_drafts_package_lpa
        CHECK (package_lpa IS NULL OR package_lpa >= 0),

    CONSTRAINT chk_drive_drafts_minimum_cgpa
        CHECK (minimum_cgpa IS NULL OR minimum_cgpa BETWEEN 0 AND 10),

    CONSTRAINT chk_drive_drafts_maximum_backlogs
        CHECK (maximum_backlogs IS NULL OR maximum_backlogs >= 0),

    CONSTRAINT chk_drive_drafts_status
        CHECK (status = 'DRAFT')
);
