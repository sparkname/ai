-- =====================================================
-- AI Interview Database - V2
-- 添加数据库索引以优化查询性能
-- =====================================================

-- 用户表索引
CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_users_created_at ON users(created_at);

-- 面试记录表索引
CREATE INDEX IF NOT EXISTS idx_interview_records_user_id ON interview_records(user_id);
CREATE INDEX IF NOT EXISTS idx_interview_records_created_at ON interview_records(created_at);
CREATE INDEX IF NOT EXISTS idx_interview_records_status ON interview_records(status);
CREATE INDEX IF NOT EXISTS idx_interview_records_user_status ON interview_records(user_id, status);
CREATE INDEX IF NOT EXISTS idx_interview_records_user_created ON interview_records(user_id, created_at DESC);

-- 面试消息表索引
CREATE INDEX IF NOT EXISTS idx_interview_messages_record_id ON interview_messages(record_id);
CREATE INDEX IF NOT EXISTS idx_interview_messages_record_order ON interview_messages(record_id, message_order);

-- 面试评估表索引
CREATE INDEX IF NOT EXISTS idx_interview_evaluations_record_id ON interview_evaluations(record_id);
