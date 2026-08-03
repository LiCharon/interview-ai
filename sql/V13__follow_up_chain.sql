-- ====================================================
-- V13: 追问链完整存储
-- interview_question 增加 follow_ups 列，存放完整追问链（JSON 数组）。
-- 修复原单列 follow_up_question 第二层追问覆盖第一层、链断裂的问题。
-- 第 1 层追问仍镜像写入 follow_up_question 旧列（兼容 pipeline 模式与旧数据）。
-- ====================================================

USE interview_ai;

-- 复用 V7/V12 的幂等存储过程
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

CALL add_column_if_not_exists('interview_question', 'follow_ups',
    "TEXT COMMENT '追问链(JSON数组) [{question,answer,score,feedback},...]'");

DROP PROCEDURE IF EXISTS add_column_if_not_exists;
