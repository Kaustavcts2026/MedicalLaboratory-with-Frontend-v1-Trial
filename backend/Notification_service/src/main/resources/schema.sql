CREATE DATABASE IF NOT EXISTS notification_db;
USE notification_db;

CREATE TABLE IF NOT EXISTS notification (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    username   VARCHAR(255),
    message    TEXT,
    type       VARCHAR(255),
    is_read    BOOLEAN      DEFAULT FALSE,
    created_at DATETIME(6),
    sample_id  BIGINT       NULL,
    PRIMARY KEY (id)
);
