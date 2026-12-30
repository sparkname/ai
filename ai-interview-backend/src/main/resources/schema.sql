-- AI Interview Database Schema
-- 数据库初始化脚本

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(100) UNIQUE,
    nickname VARCHAR(100),
    avatar_url VARCHAR(500),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 面试记录表
CREATE TABLE IF NOT EXISTS interview_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    topic VARCHAR(100),
    company VARCHAR(100),
    position VARCHAR(100),
    difficulty VARCHAR(20) DEFAULT 'MEDIUM',
    duration_seconds INT DEFAULT 0,
    status VARCHAR(20) DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ended_at TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 面试消息表
CREATE TABLE IF NOT EXISTS interview_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    record_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    message_order INT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (record_id) REFERENCES interview_records(id) ON DELETE CASCADE
);

-- 面试评估表
CREATE TABLE IF NOT EXISTS interview_evaluations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    record_id BIGINT UNIQUE NOT NULL,
    overall_score INT,
    technical_score INT,
    communication_score INT,
    problem_solving_score INT,
    strengths TEXT,
    weaknesses TEXT,
    suggestions TEXT,
    detailed_feedback TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (record_id) REFERENCES interview_records(id) ON DELETE CASCADE
);

-- 生产环境由 Flyway 管理 schema，不再把本文件挂到 MySQL 初始化目录。
-- 如需手工初始化，请使用普通 CREATE INDEX（MySQL 8 不支持 IF NOT EXISTS）。
CREATE INDEX idx_interview_records_user_id ON interview_records(user_id);
CREATE INDEX idx_interview_records_status ON interview_records(status);
CREATE INDEX idx_interview_messages_record_id ON interview_messages(record_id);
CREATE INDEX idx_interview_evaluations_record_id ON interview_evaluations(record_id);
