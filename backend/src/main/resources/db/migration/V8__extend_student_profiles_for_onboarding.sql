ALTER TABLE student_profiles
    ADD COLUMN phone_number VARCHAR(20) NULL,
    ADD COLUMN skills TEXT NULL,
    ADD COLUMN github_url VARCHAR(500) NULL,
    ADD COLUMN linkedin_url VARCHAR(500) NULL,
    ADD COLUMN portfolio_url VARCHAR(500) NULL,
    ADD COLUMN profile_state VARCHAR(30) NOT NULL DEFAULT 'DRAFT';

CREATE INDEX idx_student_profiles_profile_state
    ON student_profiles(profile_state);
