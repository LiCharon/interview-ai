-- ====================================================
-- V17: 公共内容状态（发布 / 下架）与维护者归属
--
-- 对应《JavaEE课设改造计划》第 2 节：维护者可更新公共内容，
-- 修改或下架后不影响历史报告；学生只读公共库。
-- 下架只改状态，不物理删除，历史面试记录与详情仍可回看。
-- 幂等：可重复执行。
-- ====================================================
USE interview_ai;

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

-- 公共面经：默认视为已发布，历史数据不消失
CALL add_column_if_not_exists('interview_experience', 'status',
    "VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态(PUBLISHED/UNPUBLISHED/DRAFT)'");
CALL add_column_if_not_exists('interview_experience', 'version',
    "INT NOT NULL DEFAULT 1 COMMENT '版本号，改版时自增'");
CALL add_column_if_not_exists('interview_experience', 'created_by',
    "BIGINT UNSIGNED DEFAULT NULL COMMENT '发布者用户ID'");

-- 记录加列前的状态：只在首次加列时回填，避免重复执行把维护者手动下架的内容又公开
SET @had_status := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_entry' AND COLUMN_NAME = 'status');

-- 知识条目：只有明确发布过的才算公共内容
CALL add_column_if_not_exists('knowledge_entry', 'status',
    "VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT '状态(PUBLISHED/UNPUBLISHED/DRAFT)'");
CALL add_column_if_not_exists('knowledge_entry', 'version',
    "INT NOT NULL DEFAULT 1 COMMENT '版本号，改版时自增'");
CALL add_column_if_not_exists('knowledge_entry', 'created_by',
    "BIGINT UNSIGNED DEFAULT NULL COMMENT '发布到公共库的维护者ID'");

-- 回填：已有公开笔记视为已发布（仅首次加列时执行）
SET @backfill_sql := IF(@had_status = 0,
    'UPDATE `knowledge_entry` SET `status` = ''PUBLISHED'' WHERE `is_public` = 1',
    'SELECT 1');
PREPARE backfill_stmt FROM @backfill_sql;
EXECUTE backfill_stmt;
DEALLOCATE PREPARE backfill_stmt;

-- 索引（幂等）
SET @idx_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_experience' AND INDEX_NAME = 'idx_status');
SET @idx_sql := IF(@idx_exists = 0, 'ALTER TABLE `interview_experience` ADD INDEX `idx_status` (`status`)', 'SELECT 1');
PREPARE s1 FROM @idx_sql; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @idx_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_entry' AND INDEX_NAME = 'idx_status');
SET @idx_sql := IF(@idx_exists = 0, 'ALTER TABLE `knowledge_entry` ADD INDEX `idx_status` (`status`)', 'SELECT 1');
PREPARE s2 FROM @idx_sql; EXECUTE s2; DEALLOCATE PREPARE s2;

DROP PROCEDURE IF EXISTS add_column_if_not_exists;
