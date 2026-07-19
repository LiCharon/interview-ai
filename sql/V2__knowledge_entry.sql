-- ========================================
-- V2: 个人知识库表
-- 核心功能：笔记管理 + Embedding 语义搜索
-- ========================================
USE interview_ai;

CREATE TABLE IF NOT EXISTS `knowledge_entry` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT UNSIGNED NOT NULL COMMENT '所属用户ID',
    `title` VARCHAR(200) NOT NULL COMMENT '笔记标题',
    `content` MEDIUMTEXT NOT NULL COMMENT '笔记正文(Markdown)',
    `category` VARCHAR(50) NOT NULL DEFAULT 'INTERVIEW_NOTE' COMMENT '分类: INTERVIEW_NOTE=面试笔记, RESUME_MATERIAL=简历素材',
    `subcategory` VARCHAR(50) DEFAULT NULL COMMENT '子分类(如: Java/前端/算法)',
    `tags` VARCHAR(500) DEFAULT NULL COMMENT 'AI自动生成标签,逗号分隔',
    `source_url` VARCHAR(500) DEFAULT NULL COMMENT '来源链接',
    `is_public` TINYINT NOT NULL DEFAULT 0 COMMENT '是否公开: 0=私有, 1=公开(展示在面经库)',
    `ai_summary` TEXT COMMENT 'AI自动生成的摘要',
    `embedding` LONGTEXT COMMENT '文本向量嵌入(JSON浮点数组, bge-large-zh-v1.5 1024维)',
    `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览数',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_category` (`category`),
    INDEX `idx_is_public` (`is_public`),
    INDEX `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='个人知识库笔记表';
