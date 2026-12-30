-- 记录评估开始时间，便于识别中断后一直停在 PENDING 的任务。
ALTER TABLE interview_records
    ADD COLUMN evaluation_started_at TIMESTAMP NULL;
