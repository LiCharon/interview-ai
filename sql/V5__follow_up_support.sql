-- ====================================================
-- V5: 面试↔知识库联动 — 追问支持 + 薄弱点分析
-- 1. interview_question 追加追问回答字段
-- 2. interview_record 追加薄弱点分析缓存
-- ====================================================

ALTER TABLE interview_question
  ADD COLUMN follow_up_answer TEXT COMMENT '追问回答',
  ADD COLUMN follow_up_score DECIMAL(5,2) COMMENT '追问得分(0-100)',
  ADD COLUMN follow_up_feedback TEXT COMMENT '追问AI反馈',
  ADD COLUMN follow_up_answered_at DATETIME COMMENT '追问回答时间';

ALTER TABLE interview_record
  ADD COLUMN weak_topics_json MEDIUMTEXT COMMENT '薄弱知识点分析结果(JSON)';
