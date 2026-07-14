-- ============================================
-- AI 面试模拟系统 — 数据库建表脚本
-- ============================================

CREATE DATABASE IF NOT EXISTS interview_ai
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE interview_ai;

-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `username`    VARCHAR(50)     NOT NULL COMMENT '用户名',
    `password`    VARCHAR(255)    NOT NULL COMMENT '加密密码(BCrypt)',
    `nickname`    VARCHAR(50)     DEFAULT NULL COMMENT '昵称',
    `email`       VARCHAR(100)    DEFAULT NULL COMMENT '邮箱',
    `avatar_url`  VARCHAR(255)    DEFAULT NULL COMMENT '头像URL',
    `target_position` VARCHAR(100) DEFAULT NULL COMMENT '求职意向',
    `created_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 面试记录表
CREATE TABLE IF NOT EXISTS `interview_record` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    `user_id`         BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    `position`        VARCHAR(100)    DEFAULT NULL COMMENT '面试岗位',
    `company`         VARCHAR(100)    DEFAULT NULL COMMENT '目标公司',
    `difficulty`      VARCHAR(20)     NOT NULL COMMENT '难度(EASY/MEDIUM/HARD)',
    `job_type`        VARCHAR(30)     NOT NULL COMMENT '实习类型(DAILY_INTERN/TRANSFER_INTERN/FULLTIME)',
    `focus_areas`     VARCHAR(255)    DEFAULT NULL COMMENT '侧重方向(逗号分隔)',
    `jd_content`      TEXT            COMMENT '岗位JD原文',
    `resume_content`  TEXT            COMMENT '简历文本',
    `resume_filename` VARCHAR(255)    DEFAULT NULL COMMENT '简历文件名',
    `question_count`  INT             NOT NULL DEFAULT 5 COMMENT '题目总数',
    `total_score`     DECIMAL(5,2)    DEFAULT NULL COMMENT '总分',
    `status`          VARCHAR(20)     NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '状态(IN_PROGRESS/COMPLETED/ABORTED)',
    `report`          TEXT            COMMENT '面试报告(Markdown)',
    `started_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开始时间',
    `finished_at`     DATETIME        DEFAULT NULL COMMENT '结束时间',
    `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_status` (`status`),
    KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试记录表';

-- 面试题目表
CREATE TABLE IF NOT EXISTS `interview_question` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '题目ID',
    `record_id`        BIGINT UNSIGNED NOT NULL COMMENT '面试记录ID',
    `question`         TEXT            NOT NULL COMMENT '题目内容',
    `question_type`    VARCHAR(30)     NOT NULL COMMENT '题型(RESUME_DEEP_DIVE/JD_GAP/TECH_BASIC/PROJECT/BEHAVIOR)',
    `expected_points`  TEXT            COMMENT 'AI期望得分点(JSON数组)',
    `user_answer`      TEXT            COMMENT '用户回答',
    `score`            DECIMAL(5,2)    DEFAULT NULL COMMENT '得分',
    `score_breakdown`  TEXT            COMMENT '评分明细JSON(correctness/depth/expression)',
    `feedback`         TEXT            COMMENT 'AI反馈',
    `supplement`       TEXT            COMMENT '补充知识点/参考回答',
    `follow_up_question` TEXT          COMMENT 'AI追问',
    `question_order`   INT             NOT NULL DEFAULT 0 COMMENT '题号',
    `answered_at`      DATETIME        DEFAULT NULL COMMENT '回答时间',
    `created_at`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_record_id` (`record_id`),
    KEY `idx_question_type` (`question_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面试题目表';

-- 面经表
CREATE TABLE IF NOT EXISTS `interview_experience` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '面经ID',
    `company`         VARCHAR(100)    NOT NULL COMMENT '公司名',
    `position`        VARCHAR(100)    NOT NULL COMMENT '岗位',
    `job_type`        VARCHAR(30)     DEFAULT NULL COMMENT '实习类型',
    `title`           VARCHAR(200)    NOT NULL COMMENT '面经标题',
    `content`         MEDIUMTEXT      NOT NULL COMMENT '面经正文(Markdown)',
    `source`          VARCHAR(255)    DEFAULT NULL COMMENT '来源',
    `tags`            VARCHAR(255)    DEFAULT NULL COMMENT '标签(逗号分隔)',
    `questions_json`  TEXT            COMMENT '面试题列表(JSON)',
    `difficulty_level` VARCHAR(20)    DEFAULT NULL COMMENT '难度(EASY/MEDIUM/HARD)',
    `view_count`      INT             NOT NULL DEFAULT 0 COMMENT '浏览数',
    `created_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_company` (`company`),
    KEY `idx_position` (`position`),
    KEY `idx_view_count` (`view_count`),
    FULLTEXT KEY `ft_content` (`title`, `content`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='面经表';
