-- ====================================================
-- V19: interview_record.total_score 重命名为 avg_score
--
-- 该列实际保存各题平均分，原字段名与含义不符。改名后实体、VO 与前端字段
-- 统一为 avgScore。单题评分的 totalScore（答题/追问响应）语义正确，保持不变。
-- 幂等：旧列不存在时执行 SELECT 1。
-- ====================================================
USE interview_ai;

SET @has_old := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'interview_record'
      AND COLUMN_NAME = 'total_score'
);

SET @rename_sql := IF(@has_old = 1,
    'ALTER TABLE `interview_record` CHANGE COLUMN `total_score` `avg_score` DECIMAL(5,2) DEFAULT NULL COMMENT ''各题平均分''',
    'SELECT 1');
PREPARE stmt FROM @rename_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_record'
  AND COLUMN_NAME IN ('total_score', 'avg_score');
