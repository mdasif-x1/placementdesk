CREATE TABLE account_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    actor_user_id BIGINT NOT NULL,
    target_user_id BIGINT NOT NULL,

    event_type VARCHAR(30) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_account_audit_actor
        FOREIGN KEY (actor_user_id) REFERENCES users(id),

    CONSTRAINT fk_account_audit_target
        FOREIGN KEY (target_user_id) REFERENCES users(id),

    INDEX idx_account_audit_target_created
        (target_user_id, created_at)
);
