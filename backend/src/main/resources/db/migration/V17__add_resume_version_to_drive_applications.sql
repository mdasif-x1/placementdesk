-- V17: Add active resume version snapshot to drive applications for immutable audit trail
ALTER TABLE drive_applications
    ADD COLUMN resume_version_id BIGINT NULL;

-- Backfill existing applications if any (using active resume version from student_resume_selections)
UPDATE drive_applications da
JOIN student_profiles sp ON sp.user_id = da.student_id
JOIN student_resume_selections srs ON srs.student_profile_id = sp.id
SET da.resume_version_id = srs.resume_version_id
WHERE da.resume_version_id IS NULL;

-- Now add foreign key constraint and non-null constraint
ALTER TABLE drive_applications
    ADD CONSTRAINT fk_drive_application_resume_version
        FOREIGN KEY (resume_version_id)
        REFERENCES student_resume_versions(id);
