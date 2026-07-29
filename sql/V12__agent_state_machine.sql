-- ====================================================
-- V12: Agent 模式增强 — 显式状态机 + 薄弱点分析
-- ====================================================

USE interview_ai;

-- 复用 V7 的幂等存储过程
DELIMITER $$

DROP PROCEDURE IF EXISTS add_column_if_not_exists$$

CREATE PROCEDURE add_column_if_not_exists(
    IN tbl_name VARCHAR(64),
    IN col_name VARCHAR(64),
    IN col_def VARCHAR(256)
)
BEGIN
    DECLARE col_exists INT DEFAULT 0;
    SELECT COUNT(*) INTO col_exists
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND COLUMN_NAME = col_name;

    IF col_exists = 0 THEN
        SET @sql = CONCAT('ALTER TABLE ', tbl_name, ' ADD COLUMN ', col_name, ' ', col_def);
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$

DELIMITER ;

-- agent_state: 显式状态机，解决面试中断后无法恢复的问题
-- AWAITING_ANSWER / EVALUATING / AWAITING_DECISION / COMPLETED
CALL add_column_if_not_exists('interview_record', 'agent_state',
    "VARCHAR(30) DEFAULT NULL COMMENT 'Agent 状态: AWAITING_ANSWER/EVALUATING/AWAITING_DECISION/COMPLETED'");

-- 为已有的 COMPLETED 面试回填状态
UPDATE interview_record SET agent_state = 'COMPLETED'
WHERE mode = 'AGENT' AND status = 'COMPLETED' AND agent_state IS NULL;

DROP PROCEDURE IF EXISTS add_column_if_not_exists;
