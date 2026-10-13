CREATE TABLE student_projects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_profile_id BIGINT NOT NULL,
    project_name VARCHAR(150) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    technologies VARCHAR(500) NOT NULL,
    repository_url VARCHAR(500) NULL,
    live_url VARCHAR(500) NULL,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT fk_student_projects_profile
        FOREIGN KEY (student_profile_id)
        REFERENCES student_profiles(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_student_projects_display_order
        CHECK (display_order >= 0)
);

CREATE INDEX idx_student_projects_profile_order
    ON student_projects(student_profile_id, display_order);


CREATE TABLE student_internships (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_profile_id BIGINT NOT NULL,
    organization_name VARCHAR(200) NOT NULL,
    role VARCHAR(150) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    description VARCHAR(1000) NULL,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT fk_student_internships_profile
        FOREIGN KEY (student_profile_id)
        REFERENCES student_profiles(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_student_internships_dates
        CHECK (end_date IS NULL OR end_date >= start_date),

    CONSTRAINT chk_student_internships_display_order
        CHECK (display_order >= 0)
);

CREATE INDEX idx_student_internships_profile_order
    ON student_internships(student_profile_id, display_order);


CREATE TABLE student_certifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_profile_id BIGINT NOT NULL,
    certification_name VARCHAR(200) NOT NULL,
    issuing_organization VARCHAR(200) NOT NULL,
    issue_date DATE NULL,
    credential_url VARCHAR(500) NULL,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT fk_student_certifications_profile
        FOREIGN KEY (student_profile_id)
        REFERENCES student_profiles(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_student_certifications_display_order
        CHECK (display_order >= 0)
);

CREATE INDEX idx_student_certifications_profile_order
    ON student_certifications(student_profile_id, display_order);
