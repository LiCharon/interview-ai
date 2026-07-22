-- ====================================================
-- V9: 父子双层分块
-- 父块（PARENT）：LLM 语义切分，存完整原文上下文
-- 子块（CHILD）：递归规则拆分子块，存向量用于检索
-- 检索时命中子块 → 返回所属父块完整内容 → LLM 拿到完整段落
-- ====================================================

ALTER TABLE knowledge_chunk
    ADD COLUMN chunk_type VARCHAR(10) NOT NULL DEFAULT 'CHILD' COMMENT 'CHILD=子块(有向量,用于检索) | PARENT=父块(无向量,存完整上下文)',
    ADD COLUMN parent_id BIGINT UNSIGNED DEFAULT NULL COMMENT '所属父块ID(子块)→关联父块原文',
    ADD INDEX idx_parent_id (parent_id),
    ADD INDEX idx_chunk_type (chunk_type);
