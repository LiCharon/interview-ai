-- ====================================================
-- V16: 岗位字典 + 公共题库 + 会话快照列
--
-- 对应《JavaEE课设改造计划》第 2 节：
--   岗位三选一；题目记录题型/知识点/适用岗位/难度/来源/考察点/参考材料；
--   同一题可归属多个岗位，按岗位分别设置考察优先级、追问方向和评分要点；
--   会话保存当时的考察与评价依据，维护者改版/下架不影响历史。
-- 幂等：可重复执行（建表 IF NOT EXISTS、加列走存储过程、种子按题目去重）。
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

-- ========== 1. 岗位字典 ==========
CREATE TABLE IF NOT EXISTS `job_position` (
    `code`       VARCHAR(32)  NOT NULL COMMENT '岗位编码(JAVA_BACKEND/WEB_FRONTEND/AI_APP)',
    `name`       VARCHAR(64)  NOT NULL COMMENT '岗位名称',
    `description` VARCHAR(255) DEFAULT NULL COMMENT '训练内容概述',
    `sort_no`    INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    `is_enabled` TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用: 0=停用, 1=启用',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`code`),
    KEY `idx_enabled_sort` (`is_enabled`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位字典（课设锁定三个计算机岗位）';

INSERT INTO `job_position` (`code`, `name`, `description`, `sort_no`, `is_enabled`) VALUES
('JAVA_BACKEND', 'Java 后端', '并发、事务、缓存、接口异常排查', 1, 1),
('WEB_FRONTEND', 'Web 前端', '浏览器、请求竞态、渲染与交互', 2, 1),
('AI_APP',       'AI 应用开发', 'RAG 检索质量、Agent 工具调用与失败恢复', 3, 1)
ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `description` = VALUES(`description`), `sort_no` = VALUES(`sort_no`);

-- ========== 2. 公共题库 ==========
CREATE TABLE IF NOT EXISTS `question_bank` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `question`         TEXT            NOT NULL COMMENT '题目内容',
    `question_type`    VARCHAR(30)     NOT NULL COMMENT '题型(TECH_BASIC/PROJECT/SCENARIO/BEHAVIOR/RESUME_DEEP_DIVE/JD_GAP)',
    `knowledge_point`  VARCHAR(128)    DEFAULT NULL COMMENT '知识点',
    `difficulty`       VARCHAR(20)     NOT NULL DEFAULT 'MEDIUM' COMMENT '难度(EASY/MEDIUM/HARD)',
    `source`           VARCHAR(32)     NOT NULL DEFAULT 'PUBLIC_MATERIAL' COMMENT '来源(PUBLIC_MATERIAL/EXPERIENCE/OFFICIAL_DOC/MODEL_COMMON)',
    `source_ref`       VARCHAR(255)    DEFAULT NULL COMMENT '来源说明或链接',
    `reference_material` TEXT          COMMENT '参考材料（评价时可引用的依据）',
    `status`           VARCHAR(20)     NOT NULL DEFAULT 'DRAFT' COMMENT '状态(DRAFT/PUBLISHED/UNPUBLISHED)',
    `version`          INT             NOT NULL DEFAULT 1 COMMENT '版本号，改版时自增',
    `created_by`       BIGINT UNSIGNED DEFAULT NULL COMMENT '创建者用户ID，系统种子为空',
    `created_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_status_type` (`status`, `question_type`),
    KEY `idx_knowledge_point` (`knowledge_point`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公共题库（由资料维护者维护，学生只读）';

CREATE TABLE IF NOT EXISTS `question_bank_position` (
    `bank_id`             BIGINT UNSIGNED NOT NULL COMMENT '题库ID',
    `position_code`       VARCHAR(32)     NOT NULL COMMENT '岗位编码',
    `priority`            TINYINT         NOT NULL DEFAULT 3 COMMENT '考察优先级: 1最高, 3补充',
    `follow_up_direction` VARCHAR(500)    DEFAULT NULL COMMENT '该岗位的追问方向',
    `scoring_points`      TEXT            COMMENT '该岗位的评分要点(JSON数组)',
    `created_at`          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`bank_id`, `position_code`),
    KEY `idx_position_priority` (`position_code`, `priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目与岗位关联（同题多岗位，差异落在这里）';

-- ========== 3. 会话快照列 ==========
CALL add_column_if_not_exists('interview_record', 'position_code',
    "VARCHAR(32) DEFAULT NULL COMMENT '岗位编码，旧记录为空'");
CALL add_column_if_not_exists('interview_record', 'jd_source',
    "VARCHAR(16) DEFAULT 'LEGACY' COMMENT 'JD来源(REAL/GENERATED/LEGACY)'");
CALL add_column_if_not_exists('interview_record', 'jd_confirmed',
    "TINYINT DEFAULT 1 COMMENT '生成JD是否已确认: 0=未确认, 1=已确认/无需确认'");
CALL add_column_if_not_exists('interview_record', 'exam_profile_snapshot',
    "TEXT COMMENT '本场考察与评价依据快照(岗位/优先级/追问方向/评分要点/版本)'");
CALL add_column_if_not_exists('interview_record', 'prompt_version',
    "VARCHAR(16) DEFAULT '1' COMMENT '出题与评分提示词版本'");

CALL add_column_if_not_exists('interview_question', 'bank_id',
    "BIGINT UNSIGNED DEFAULT NULL COMMENT '来源题库ID，生成为空'");
CALL add_column_if_not_exists('interview_question', 'source',
    "VARCHAR(20) DEFAULT 'LEGACY' COMMENT '依据来源(RESUME/PUBLIC_MATERIAL/MODEL_COMMON/LEGACY)'");
CALL add_column_if_not_exists('interview_question', 'knowledge_point',
    "VARCHAR(128) DEFAULT NULL COMMENT '知识点'");
CALL add_column_if_not_exists('interview_question', 'score_profile',
    "VARCHAR(64) DEFAULT NULL COMMENT '评分维度档位标识，如 JAVA_BACKEND:SCENARIO'");

-- 索引（幂等）
SET @idx_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_record' AND INDEX_NAME = 'idx_position_code');
SET @idx_sql := IF(@idx_exists = 0, 'ALTER TABLE `interview_record` ADD INDEX `idx_position_code` (`position_code`)', 'SELECT 1');
PREPARE s1 FROM @idx_sql; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @idx_exists := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'interview_question' AND INDEX_NAME = 'idx_bank_id');
SET @idx_sql := IF(@idx_exists = 0, 'ALTER TABLE `interview_question` ADD INDEX `idx_bank_id` (`bank_id`)', 'SELECT 1');
PREPARE s2 FROM @idx_sql; EXECUTE s2; DEALLOCATE PREPARE s2;

-- ========== 4. 旧记录回填 ==========
-- 只按岗位名做粗映射，不改写 position 原文；映射不到的留空，前端回落到原文展示。
UPDATE `interview_record` SET `position_code` = 'JAVA_BACKEND'
WHERE `position_code` IS NULL
  AND (`position` LIKE '%Java%' OR `position` LIKE '%后端%' OR `position` LIKE '%服务端%');

UPDATE `interview_record` SET `position_code` = 'WEB_FRONTEND'
WHERE `position_code` IS NULL
  AND (`position` LIKE '%前端%' OR `position` LIKE '%Web%' OR `position` LIKE '%Vue%');

UPDATE `interview_record` SET `position_code` = 'AI_APP'
WHERE `position_code` IS NULL
  AND (`position` LIKE '%AI%' OR `position` LIKE '%算法%' OR `position` LIKE '%大模型%' OR `position` LIKE '%RAG%');

UPDATE `interview_record` SET `jd_source` = 'LEGACY' WHERE `jd_source` IS NULL;
UPDATE `interview_record` SET `prompt_version` = '1' WHERE `prompt_version` IS NULL;
UPDATE `interview_question` SET `source` = 'LEGACY' WHERE `source` IS NULL;

-- ========== 5. 场景题种子（3 岗 × 3 题，后续由资料维护者扩充） ==========
INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '订单查询接口在高峰期从 80ms 涨到 1.2s，你会按什么顺序定位问题？', 'SCENARIO', '接口性能排查', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '排查顺序通常为：确认现象与范围 → 分段计时（网关/应用/DB/缓存）→ 慢 SQL 与索引 → 连接池与线程池 → 下游依赖。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '订单查询接口在高峰期从 80ms 涨到 1.2s，你会按什么顺序定位问题？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '支付回调被重复投递，出现重复扣款，你会怎样设计幂等？', 'SCENARIO', '幂等与事务', 'HARD',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '可从业务唯一键、状态机、去重表、数据库唯一约束、消息去重几个角度设计，并说明失败重试与补偿。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '支付回调被重复投递，出现重复扣款，你会怎样设计幂等？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '业务允许秒级不一致，缓存与数据库双写你如何取舍？', 'SCENARIO', '缓存一致性', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '需要说明更新顺序、删除缓存的重试、延迟双删的适用边界，以及对不一致窗口的业务兜底。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '业务允许秒级不一致，缓存与数据库双写你如何取舍？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '列表页快速切换筛选条件时，后发请求先返回导致内容错乱，你怎么处理？', 'SCENARIO', '请求竞态', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '常见方案：请求取消、递增序号丢弃过期响应、防抖节流、以查询条件作为渲染校验。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '列表页快速切换筛选条件时，后发请求先返回导致内容错乱，你怎么处理？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '首屏三秒白屏，你如何判断瓶颈在网络、资源还是渲染？', 'SCENARIO', '性能诊断', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '看 timeline：TTFB、资源瀑布、主线程长任务、LCP；再区分服务端慢、资源大、渲染阻塞。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '首屏三秒白屏，你如何判断瓶颈在网络、资源还是渲染？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '组件拆分后 props 层层透传，状态该放在组件内、父级还是全局？', 'SCENARIO', '状态管理', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '按状态的生命周期与共享范围判断：局部状态内聚、跨层用 provide/inject 或状态库，并说明避免过度全局化。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '组件拆分后 props 层层透传，状态该放在组件内、父级还是全局？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '检索结果与问题明显不相关，你会按什么顺序排查 RAG 链路？', 'SCENARIO', 'RAG 检索质量', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '依次看分块粒度、向量质量、召回数量、查询改写、混合检索权重、rerank，最后才怀疑模型。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '检索结果与问题明显不相关，你会按什么顺序排查 RAG 链路？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Agent 调用外部工具超时，如何设计失败恢复而不陷入死循环？', 'SCENARIO', 'Agent 失败恢复', 'HARD',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '要有超时、重试上限、降级路径、幂等工具调用和终止条件，并说明如何把失败原因回传给模型。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Agent 调用外部工具超时，如何设计失败恢复而不陷入死循环？');

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '如何验证一次提示词改动确实提升了回答质量，而不是碰巧变好？', 'SCENARIO', '效果评估', 'MEDIUM',
       'PUBLIC_MATERIAL', '岗位常见情境整理', '需要固定评测集、明确指标（相关性/忠实度/格式合规）、重复采样看稳定性，并保留人工复核样本。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '如何验证一次提示词改动确实提升了回答质量，而不是碰巧变好？');

-- 岗位差异：优先级、追问方向、评分要点（同题在不同岗位要求不同，这里以场景题为例）
INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：如何证明慢在数据库而不是应用？慢 SQL 的具体特征是什么？',
       '["排查顺序是否分层", "能否说出具体证据（耗时分布、慢日志）", "是否提到连接池与下游依赖", "是否给出验证方式"]'
FROM `question_bank` WHERE `question` = '订单查询接口在高峰期从 80ms 涨到 1.2s，你会按什么顺序定位问题？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：去重键怎么选？并发下唯一约束冲突如何处理？',
       '["是否给出业务唯一键", "是否区分重试与重复请求", "并发场景下的约束设计", "失败补偿是否交代"]'
FROM `question_bank` WHERE `question` = '支付回调被重复投递，出现重复扣款，你会怎样设计幂等？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：删除缓存失败怎么办？延迟双删解决什么问题、又引入什么问题？',
       '["更新与删除顺序是否讲清", "是否说明不一致窗口", "失败重试与兜底", "对业务影响的判断"]'
FROM `question_bank` WHERE `question` = '业务允许秒级不一致，缓存与数据库双写你如何取舍？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：取消请求和丢弃响应各有什么代价？如何验证修好了？',
       '["是否识别出竞态而非接口慢", "方案是否覆盖用户连续操作", "有无加载态与错误态处理", "验证方式是否可执行"]'
FROM `question_bank` WHERE `question` = '列表页快速切换筛选条件时，后发请求先返回导致内容错乱，你怎么处理？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：LCP 之外还看哪些指标？首屏优化做过哪些取舍？',
       '["是否用数据定位而非猜", "是否区分网络/资源/渲染", "优化手段是否具体", "是否说明收益与代价"]'
FROM `question_bank` WHERE `question` = '首屏三秒白屏，你如何判断瓶颈在网络、资源还是渲染？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：什么情况下不该引入全局状态库？',
       '["是否按状态范围判断", "是否提到性能与可维护性代价", "组件边界是否清楚", "有无具体例子"]'
FROM `question_bank` WHERE `question` = '组件拆分后 props 层层透传，状态该放在组件内、父级还是全局？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：怎么判断是召回问题还是生成问题？分块粒度如何影响结果？',
       '["是否按链路分段定位", "是否提到分块与向量质量", "是否考虑查询改写与 rerank", "验证方式是否可复现"]'
FROM `question_bank` WHERE `question` = '检索结果与问题明显不相关，你会按什么顺序排查 RAG 链路？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：重试会不会造成重复副作用？终止条件写在哪？',
       '["是否有超时与重试上限", "工具调用幂等", "降级路径", "终止条件与状态机设计"]'
FROM `question_bank` WHERE `question` = 'Agent 调用外部工具超时，如何设计失败恢复而不陷入死循环？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：样本量多大才够？如何避免评测集泄漏？',
       '["是否有固定评测集", "指标是否可量化", "是否考虑重复采样稳定性", "人工复核如何安排"]'
FROM `question_bank` WHERE `question` = '如何验证一次提示词改动确实提升了回答质量，而不是碰巧变好？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

DROP PROCEDURE IF EXISTS add_column_if_not_exists;
