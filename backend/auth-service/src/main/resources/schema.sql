CREATE DATABASE IF NOT EXISTS auth_db;
USE auth_db;

CREATE TABLE IF NOT EXISTS users (
    id       BIGINT       NOT NULL AUTO_INCREMENT,
    username VARCHAR(255) NOT NULL,
    password VARCHAR(255),
    role     VARCHAR(50),
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username)
);

CREATE TABLE IF NOT EXISTS audit_log (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    username  VARCHAR(255),
    role      VARCHAR(255),
    action    VARCHAR(255),
    end_point VARCHAR(255),
    timestamp DATETIME(6),
    PRIMARY KEY (id)
);
