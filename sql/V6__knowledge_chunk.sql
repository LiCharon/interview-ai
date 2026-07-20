-- ====================================================
-- V6: 知识笔记语义 Chunk 表
-- AI 分析长笔记的语义边界，切分成独立的块，
-- 每块单独生成 Embedding，提升检索精度
-- ====================================================

CREATE TABLE knowledge_chunk (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    entry_id BIGINT UNSIGNED NOT NULL COMMENT '所属笔记ID',
    chunk_index INT NOT NULL COMMENT '块序号（从0开始）',
    content TEXT NOT NULL COMMENT '块文本（200-500字）',
    embedding LONGTEXT COMMENT '块向量（1024维JSON数组）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_entry_id (entry_id),
    CONSTRAINT fk_chunk_entry FOREIGN KEY (entry_id) REFERENCES knowledge_entry(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='笔记语义分块表';
