-- ====================================================
-- V3: 检索质量评估数据集表
-- 用于 RAG 系统的 recall@K 和 MRR 定量评估
-- ====================================================

CREATE TABLE search_eval (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    eval_group VARCHAR(50) NOT NULL DEFAULT 'baseline' COMMENT '评估分组，如 baseline/chunk/hybrid',
    keyword VARCHAR(500) NOT NULL COMMENT '自然语言搜索查询',
    relevant_entry_ids TEXT NOT NULL COMMENT '人工标注的相关笔记ID列表 (JSON数组，如 [1,3,5])',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_eval_group (eval_group)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='检索质量评估标注数据集';
