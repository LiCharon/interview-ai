-- ====================================================
-- V11: ApiUsageLog 追加耗时与成功率追踪
-- ====================================================

USE interview_ai;

ALTER TABLE api_usage_log
  ADD COLUMN duration_ms INT UNSIGNED DEFAULT NULL COMMENT 'API 调用耗时(毫秒)',
  ADD COLUMN success TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否成功: 1=成功, 0=失败';

-- 方便按成功率查的索引
ALTER TABLE api_usage_log ADD INDEX idx_success (success);
