-- 记录评估生成状态，便于前端区分生成中、失败和成功。
ALTER TABLE interview_records
    ADD COLUMN evaluation_status VARCHAR(20) NULL,
    ADD COLUMN evaluation_error VARCHAR(500) NULL;
