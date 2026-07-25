-- ====================================================
-- V10: API Token 用量追踪
-- 每次调用 DeepSeek API 后自动记录 prompt/completion tokens
-- 用途：成本核算、性能分析、调用频率监控
-- ====================================================

CREATE TABLE IF NOT EXISTS api_usage_log (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT UNSIGNED COMMENT '关联用户（系统级调用可为空）',
    caller VARCHAR(200) NOT NULL COMMENT '调用方类名.方法名',
    purpose VARCHAR(30) NOT NULL COMMENT '调用用途枚举',
    model VARCHAR(50) NOT NULL COMMENT '模型名',
    prompt_tokens INT UNSIGNED DEFAULT 0 COMMENT '输入 token 数',
    completion_tokens INT UNSIGNED DEFAULT 0 COMMENT '输出 token 数',
    total_tokens INT UNSIGNED DEFAULT 0 COMMENT '总 token 数',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
    INDEX idx_user_id (user_id),
    INDEX idx_purpose (purpose),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='API Token 用量日志';
