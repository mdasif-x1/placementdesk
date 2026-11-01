CREATE TABLE announcements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    message LONGTEXT NOT NULL,
    target_audience VARCHAR(20) NOT NULL,
    target_branch VARCHAR(100) NULL,
    target_batch VARCHAR(20) NULL,
    target_drive_id BIGINT NULL,
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_announcements_drive
        FOREIGN KEY (target_drive_id)
        REFERENCES drive_drafts (id),

    CONSTRAINT fk_announcements_created_by
        FOREIGN KEY (created_by_user_id)
        REFERENCES users (id),

    INDEX idx_announcements_audience (target_audience),
    INDEX idx_announcements_created_at (created_at)
);

CREATE TABLE in_app_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    announcement_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    message LONGTEXT NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    read_at TIMESTAMP(6) NULL,
    acknowledged_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_notifications_recipient
        FOREIGN KEY (recipient_user_id)
        REFERENCES users (id),

    CONSTRAINT fk_notifications_announcement
        FOREIGN KEY (announcement_id)
        REFERENCES announcements (id),

    INDEX idx_notifications_recipient_status (recipient_user_id, status),
    INDEX idx_notifications_recipient_created (recipient_user_id, created_at)
);
