-- V7: Agent模式面试 — 新增 mode 和 conversation_history 字段（幂等，可重复执行）
-- 使用存储过程检查列是否存在，避免 "Duplicate column" 错误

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

-- 逐列添加，已存在的跳过
CALL add_column_if_not_exists('interview_record', 'mode',
    "VARCHAR(20) NOT NULL DEFAULT 'PIPELINE' COMMENT '面试模式: PIPELINE/AGENT'");

CALL add_column_if_not_exists('interview_record', 'conversation_history',
    'MEDIUMTEXT COMMENT ''Agent对话历史JSON数组''');

-- 清理存储过程
DROP PROCEDURE IF EXISTS add_column_if_not_exists;
