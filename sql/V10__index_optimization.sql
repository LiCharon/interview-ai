-- ====================================================
-- V10: 索引优化 — 联合索引覆盖高频查询
-- 目标：消除 filesort，让 WHERE + ORDER BY 一口走完
-- ====================================================

USE interview_ai;

-- 1. knowledge_entry: "我的笔记按时间倒序" — 最频繁查询
--    覆盖: WHERE user_id = ? ORDER BY created_at DESC
ALTER TABLE knowledge_entry ADD INDEX idx_user_created (user_id, created_at);

-- 2. interview_record: "我的面试记录按时间倒序"
--    覆盖: WHERE user_id = ? ORDER BY created_at DESC
ALTER TABLE interview_record ADD INDEX idx_user_created (user_id, created_at);

-- 3. api_usage_log: "某用户的 API 调用记录"
--    覆盖: WHERE user_id = ? ORDER BY created_at DESC
ALTER TABLE api_usage_log ADD INDEX idx_user_created (user_id, created_at);

-- 4. api_usage_log: "某用途最近消耗" — 成本核算用
--    覆盖: WHERE purpose = ? AND created_at > ? / ORDER BY created_at DESC
ALTER TABLE api_usage_log ADD INDEX idx_purpose_created (purpose, created_at);
