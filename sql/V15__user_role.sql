-- ====================================================
-- V15: 用户角色（学生 / 资料维护者）
-- 1. user 增加 role 列，默认 STUDENT，历史账号自动归为学生
-- 2. 维护者不在此脚本写死，由注册时校验维护码后赋值（见 UserServiceImpl）
-- 幂等：可重复执行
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

CALL add_column_if_not_exists('user', 'role',
    "VARCHAR(20) NOT NULL DEFAULT 'STUDENT' COMMENT '角色(STUDENT=学生, MAINTAINER=资料维护者)'");

-- 索引：按角色筛选维护者（幂等）
SET @idx_exists := (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user'
      AND INDEX_NAME = 'idx_role'
);
SET @idx_sql := IF(@idx_exists = 0,
    'ALTER TABLE `user` ADD INDEX `idx_role` (`role`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql;
EXECUTE idx_stmt;
DEALLOCATE PREPARE idx_stmt;

-- 历史数据兜底：role 为空（理论上不会发生）统一置为学生
UPDATE `user` SET `role` = 'STUDENT' WHERE `role` IS NULL OR `role` = '';

DROP PROCEDURE IF EXISTS add_column_if_not_exists;
