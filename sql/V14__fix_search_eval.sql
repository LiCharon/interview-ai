-- ====================================================
-- V14: 对齐 search_eval 表与实体/测试的列名
--
-- 背景：V3 建表用的是 keyword / relevant_entry_ids，而实体 SearchEval 与
--       RagasRetrievalComparisonTest 读的是 user_id / query / relevant_ids，
--       V8 的种子数据也按实体列插入，导致按 README 从空库导入时在 V8 中断。
-- 处理：补列并回填，旧列保留不删（评测脚本按需兼容），V8 不改。
-- 执行顺序：必须在 V3 之后、V8 之前。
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

CALL add_column_if_not_exists('search_eval', 'user_id',
    "BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '所属用户ID(0=公共评测集)'");

CALL add_column_if_not_exists('search_eval', 'query',
    "VARCHAR(500) DEFAULT NULL COMMENT '自然语言搜索查询'");

CALL add_column_if_not_exists('search_eval', 'relevant_ids',
    "TEXT COMMENT '人工标注的相关笔记ID列表(JSON数组)'");

-- 不同环境的 search_eval 可能已经是新列名（没有 keyword / relevant_entry_ids），
-- 所以下面所有涉及旧列的语句都必须先判断列是否存在，否则会报 ERROR 1054 中断脚本。
SET @has_keyword := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'search_eval' AND COLUMN_NAME = 'keyword');
SET @has_relevant_entry_ids := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'search_eval' AND COLUMN_NAME = 'relevant_entry_ids');

-- 旧列在 V3 里是 NOT NULL 且没有默认值，V8 的插入不会带这两列，严格模式下会报 1364。
-- 有旧列时放宽为可空，保证「空库按 README 建库」能一次跑通。
SET @relax_keyword := IF(@has_keyword = 1,
    'ALTER TABLE `search_eval` MODIFY COLUMN `keyword` VARCHAR(500) NULL COMMENT ''搜索查询(旧列,兼容保留)''',
    'SELECT 1');
PREPARE relax_keyword_stmt FROM @relax_keyword;
EXECUTE relax_keyword_stmt;
DEALLOCATE PREPARE relax_keyword_stmt;

SET @relax_relevant := IF(@has_relevant_entry_ids = 1,
    'ALTER TABLE `search_eval` MODIFY COLUMN `relevant_entry_ids` TEXT NULL COMMENT ''人工标注的相关笔记ID(旧列,兼容保留)''',
    'SELECT 1');
PREPARE relax_relevant_stmt FROM @relax_relevant;
EXECUTE relax_relevant_stmt;
DEALLOCATE PREPARE relax_relevant_stmt;

-- 回填：以旧列为准，只在目标列为空时写入，重复执行不会覆盖新数据
SET @backfill_query := IF(@has_keyword = 1,
    'UPDATE `search_eval` SET `query` = `keyword` WHERE (`query` IS NULL OR `query` = '''') AND `keyword` IS NOT NULL',
    'SELECT 1');
PREPARE backfill_query_stmt FROM @backfill_query;
EXECUTE backfill_query_stmt;
DEALLOCATE PREPARE backfill_query_stmt;

SET @backfill_relevant := IF(@has_relevant_entry_ids = 1,
    'UPDATE `search_eval` SET `relevant_ids` = `relevant_entry_ids` WHERE (`relevant_ids` IS NULL OR `relevant_ids` = '''') AND `relevant_entry_ids` IS NOT NULL',
    'SELECT 1');
PREPARE backfill_relevant_stmt FROM @backfill_relevant;
EXECUTE backfill_relevant_stmt;
DEALLOCATE PREPARE backfill_relevant_stmt;

DROP PROCEDURE IF EXISTS add_column_if_not_exists;
