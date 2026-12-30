-- =====================================================
-- AI Interview Database - V2
-- 添加数据库索引以优化查询性能
-- =====================================================

-- MySQL 8.0 不支持 CREATE INDEX IF NOT EXISTS。
-- Flyway 保证每个版本只执行一次，因此这里使用普通 CREATE INDEX。

-- 用户表索引
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_created_at ON users(created_at);

-- 面试记录表索引
CREATE INDEX idx_interview_records_user_id ON interview_records(user_id);
CREATE INDEX idx_interview_records_created_at ON interview_records(created_at);
CREATE INDEX idx_interview_records_status ON interview_records(status);
CREATE INDEX idx_interview_records_user_status ON interview_records(user_id, status);
CREATE INDEX idx_interview_records_user_created ON interview_records(user_id, created_at);

-- 面试消息表索引
CREATE INDEX idx_interview_messages_record_id ON interview_messages(record_id);
CREATE INDEX idx_interview_messages_record_order ON interview_messages(record_id, message_order);

-- 面试评估表索引
CREATE INDEX idx_interview_evaluations_record_id ON interview_evaluations(record_id);
