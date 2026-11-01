CREATE TABLE job_queue (
    id BIGINT NOT NULL AUTO_INCREMENT,
    job_type VARCHAR(50) NOT NULL,
    payload LONGTEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    run_after TIMESTAMP(6) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMP(6) NULL,
    locked_by VARCHAR(100) NULL,
    last_error VARCHAR(2000) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_job_queue_poll (
        status,
        run_after,
        locked_until
    ),

    INDEX idx_job_queue_status_created (
        status,
        created_at
    )
);
