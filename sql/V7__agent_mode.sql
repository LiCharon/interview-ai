-- V7: Agent模式面试 — 新增 mode 和 conversation_history 字段
ALTER TABLE interview_record
    ADD COLUMN mode VARCHAR(20) NOT NULL DEFAULT 'PIPELINE' COMMENT '面试模式: PIPELINE/AGENT',
    ADD COLUMN conversation_history MEDIUMTEXT COMMENT 'Agent对话历史JSON数组';
