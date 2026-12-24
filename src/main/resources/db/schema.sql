-- 创建数据库
CREATE DATABASE IF NOT EXISTS university_lecture_management DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE university_lecture_management;

-- 系别表
CREATE TABLE IF NOT EXISTS `department` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '系别ID',
    `department_name` VARCHAR(100) NOT NULL COMMENT '系别名称',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '系别描述',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_department_name` (`department_name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系别表';


-- 学校画像表
CREATE TABLE IF NOT EXISTS `school_profile` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '学校画像ID',
    `school_name` VARCHAR(200) NOT NULL COMMENT '学校名称',
    `profile_content` TEXT DEFAULT NULL COMMENT '办学定位、优势学科与学生群体画像',
    `min_room_capacity` INT NOT NULL DEFAULT 0 COMMENT '地点最小容量',
    `max_room_capacity` INT NOT NULL DEFAULT 0 COMMENT '地点最大容量',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_school_profile_name` (`school_name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学校画像表';

-- 地点表
CREATE TABLE IF NOT EXISTS `location` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '地点ID',
    `name` VARCHAR(200) NOT NULL COMMENT '地点名称',
    `school_name` VARCHAR(200) DEFAULT NULL COMMENT '所属学校名称',
    `longitude` DECIMAL(10,7) NOT NULL COMMENT '经度',
    `latitude` DECIMAL(10,7) NOT NULL COMMENT '纬度',
    `type` VARCHAR(50) NOT NULL COMMENT '地点类型（如building）',
    `capacity` INT NOT NULL COMMENT '地点容量',
    `address` VARCHAR(200) DEFAULT NULL COMMENT '详细地址（可选）',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_location_name` (`name`) COMMENT '地点名称唯一索引',
    KEY `idx_location_school_name` (`school_name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='地点表';
-- 用户相关表
-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `username` VARCHAR(50) NOT NULL COMMENT '用户名',
    `password` VARCHAR(100) NOT NULL COMMENT '密码',
    `real_name` VARCHAR(50) NOT NULL COMMENT '真实姓名',
    `student_teacher_id` VARCHAR(50) NOT NULL COMMENT '学号/教师编号',
    `email` VARCHAR(100) NOT NULL COMMENT '邮箱',
    `phone` VARCHAR(20) NOT NULL COMMENT '手机号',
    `avatar` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
    `department_id` BIGINT DEFAULT NULL COMMENT '系别ID',
    `title` VARCHAR(100) DEFAULT NULL COMMENT '职称或头衔',
    `bio` TEXT DEFAULT NULL COMMENT '个人简介',
    `interest_tags` JSON DEFAULT NULL COMMENT '兴趣标签(JSON格式)',
    `participation_score` DECIMAL(3,1) DEFAULT 0.0 COMMENT '参与度评分',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_student_teacher_id` (`student_teacher_id`),
    UNIQUE KEY `uk_email` (`email`),
    UNIQUE KEY `uk_phone` (`phone`),
    CONSTRAINT `fk_user_department_id` FOREIGN KEY (`department_id`) REFERENCES `department` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 角色表
CREATE TABLE IF NOT EXISTS `role` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    `role_name` VARCHAR(50) NOT NULL COMMENT '角色名称',
    `role_description` VARCHAR(200) NOT NULL COMMENT '角色描述',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_name` (`role_name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

-- 权限表
CREATE TABLE IF NOT EXISTS `permission` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '权限ID',
    `permission_code` VARCHAR(50) NOT NULL COMMENT '权限编码',
    `permission_name` VARCHAR(100) NOT NULL COMMENT '权限名称',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_permission_code` (`permission_code`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限表';

-- 用户角色关联表
CREATE TABLE IF NOT EXISTS `user_role` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `role_id` BIGINT NOT NULL COMMENT '角色ID',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
     PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
    CONSTRAINT `fk_user_role_user_id` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`),
    CONSTRAINT `fk_user_role_role_id` FOREIGN KEY (`role_id`) REFERENCES `role` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

-- 角色权限关联表
CREATE TABLE IF NOT EXISTS `role_permission` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `role_id` BIGINT NOT NULL COMMENT '角色ID',
    `permission_id` BIGINT NOT NULL COMMENT '权限ID',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
    CONSTRAINT `fk_role_permission_role_id` FOREIGN KEY (`role_id`) REFERENCES `role` (`id`),
    CONSTRAINT `fk_role_permission_permission_id` FOREIGN KEY (`permission_id`) REFERENCES `permission` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联表';

-- 讲座管理表
-- 讲座类别表
CREATE TABLE IF NOT EXISTS `lecture_category` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '类别ID',
    `parent_id` BIGINT DEFAULT NULL COMMENT '父类别ID',
    `category_name` VARCHAR(100) NOT NULL COMMENT '类别名称',
    `level` TINYINT NOT NULL COMMENT '级别(1:学科大类 2:研究方向 3:主题)',
    `heat_score` DECIMAL(3,1) DEFAULT 0.0 COMMENT '热度评分',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    CONSTRAINT `fk_lecture_category_parent_id` FOREIGN KEY (`parent_id`) REFERENCES `lecture_category` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='讲座类别表';

-- 讲座表
CREATE TABLE IF NOT EXISTS `lecture` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '讲座ID',
    `title` VARCHAR(200) NOT NULL COMMENT '标题',
    `summary` TEXT NOT NULL COMMENT '摘要',
    `content` TEXT NOT NULL COMMENT '内容',
    `seo_title` VARCHAR(200) DEFAULT NULL COMMENT 'SEO标题(AI生成)',
    `keywords` VARCHAR(200) DEFAULT NULL COMMENT '关键词(AI生成)',
    `category_id` BIGINT NOT NULL COMMENT '类别ID',
    `host_department_id` BIGINT DEFAULT NULL COMMENT '主办系别ID',
    `speaker` VARCHAR(100) NOT NULL COMMENT '主讲人',
    `location_id` BIGINT DEFAULT NULL COMMENT '关联的地点ID',
    `lecture_time` DATETIME NOT NULL COMMENT '讲座时间',
    `duration_minutes` INT NOT NULL DEFAULT 120 COMMENT '讲座时长(分钟)',
    `capacity` INT NOT NULL COMMENT '容量',
    `registered_count` INT DEFAULT 0 COMMENT '报名人数',
    `organizer_id` BIGINT NOT NULL COMMENT '组织者ID',
    `promotion_content` VARCHAR(255) DEFAULT NULL COMMENT '讲座宣传内容(图片)',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(1:未开始 2:进行中 3:已结束 4:已取消)',
    `publish_status` TINYINT NOT NULL DEFAULT 0 COMMENT '发布状态(0:未发布 1:已发布)',
    `audit_status` TINYINT NOT NULL DEFAULT 0 COMMENT '审核状态(0:无需审核(历史数据,视为已通过) 1:待审核 2:审核通过 3:已驳回)',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_lecture_location_time` (`location_id`, `lecture_time`),
    CONSTRAINT `fk_lecture_category_id` FOREIGN KEY (`category_id`) REFERENCES `lecture_category` (`id`),
    CONSTRAINT `fk_lecture_organizer_id` FOREIGN KEY (`organizer_id`) REFERENCES `user` (`id`),
    CONSTRAINT `fk_lecture_host_department_id` FOREIGN KEY (`host_department_id`) REFERENCES `department` (`id`),
    CONSTRAINT `fk_lecture_location_id` FOREIGN KEY (`location_id`) REFERENCES `location` (`id`) ON DELETE SET NULL
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='讲座表';

-- 报名与签到表
-- 报名记录表
CREATE TABLE IF NOT EXISTS `registration` (
     `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '报名ID',
     `user_id` BIGINT NOT NULL COMMENT '用户ID',
     `lecture_id` BIGINT NOT NULL COMMENT '讲座ID',
     `register_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
     `cancel_time` DATETIME DEFAULT NULL COMMENT '取消时间',
     `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态(1:已报名 2:已取消 3:历史报名-讲座恢复重新举办时归档)',
     `checkin_status` TINYINT NOT NULL DEFAULT 0 COMMENT '签到状态(0:未签到 1:已签到)',
     `checkin_time` DATETIME DEFAULT NULL COMMENT '签到时间',
     `recommend_reason` VARCHAR(500) DEFAULT NULL COMMENT '推荐理由(AI生成)',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_lecture` (`user_id`, `lecture_id`),
    CONSTRAINT `fk_registration_user_id` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`),
    CONSTRAINT `fk_registration_lecture_id` FOREIGN KEY (`lecture_id`) REFERENCES `lecture` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报名记录表';

-- 签到信息位于报名表 registration（checkin_status / checkin_time），定位签到基于 location 表经纬度
-- 原 attendance 独立签到表已于 2026-12-21 移除（签到方式改为定位签到，无需二维码/人脸识别字段）

-- 互动与反馈表
-- 互动表
CREATE TABLE IF NOT EXISTS `interaction` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '互动ID',
    `lecture_id` BIGINT NOT NULL COMMENT '讲座ID',
    `question_user_id` BIGINT NOT NULL COMMENT '提问用户ID',
    `answer_user_id` BIGINT DEFAULT NULL COMMENT '回答用户ID',
    `content` TEXT NOT NULL COMMENT '内容',
    `is_question` TINYINT NOT NULL DEFAULT 1 COMMENT '是否为提问(1:是 0:否)',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    CONSTRAINT `fk_interaction_lecture_id` FOREIGN KEY (`lecture_id`) REFERENCES `lecture` (`id`),
    CONSTRAINT `fk_interaction_question_user_id` FOREIGN KEY (`question_user_id`) REFERENCES `user` (`id`),
    CONSTRAINT `fk_interaction_answer_user_id` FOREIGN KEY (`answer_user_id`) REFERENCES `user` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='互动表';

-- 评价表
CREATE TABLE IF NOT EXISTS `evaluation` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '评价ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `lecture_id` BIGINT NOT NULL COMMENT '讲座ID',
    `score` DECIMAL(3,1) NOT NULL COMMENT '评分',
    `content` TEXT NOT NULL COMMENT '评价内容',
    `sentiment_score` DECIMAL(3,1) DEFAULT NULL COMMENT '情感极性分数',
    `improvement_suggestion` TEXT DEFAULT NULL COMMENT '改进建议(AI生成)',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_lecture` (`user_id`, `lecture_id`),
    CONSTRAINT `fk_evaluation_user_id` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`),
    CONSTRAINT `fk_evaluation_lecture_id` FOREIGN KEY (`lecture_id`) REFERENCES `lecture` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价表';

-- 通知提醒表（message / message_user 已于 2026-12-21 移除：从未被业务代码使用，通知经 WebSocket + 邮件直发）

-- AI专项表
-- 兴趣标签表
CREATE TABLE IF NOT EXISTS `interest_tag` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '标签ID',
    `tag_name` VARCHAR(50) NOT NULL COMMENT '标签名称',
    `type` TINYINT NOT NULL COMMENT '类型(1:系统生成 2:自定义)',
    `confidence_score` DECIMAL(3,1) DEFAULT 0.0 COMMENT '置信度分数',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tag_name` (`tag_name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='兴趣标签表';

-- 用户标签关联表
CREATE TABLE IF NOT EXISTS `user_interest_tag` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `tag_id` BIGINT NOT NULL COMMENT '标签ID',
    `weight` DECIMAL(3,1) DEFAULT 0.0 COMMENT '标签权重',
    `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否删除(0:未删除 1:已删除)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_tag` (`user_id`, `tag_id`),
    CONSTRAINT `fk_user_interest_tag_user_id` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`),
    CONSTRAINT `fk_user_interest_tag_tag_id` FOREIGN KEY (`tag_id`) REFERENCES `interest_tag` (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户标签关联表';

-- 推荐记录表（recommendation_log）已于 2026-12-21 移除：推荐功能从未落地，无业务代码读写；AI 助手可对话式推荐讲座（实时查询，不落库）
CREATE TABLE IF NOT EXISTS `pending_action` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '待确认动作ID',
    `user_id` BIGINT NOT NULL COMMENT '发起用户ID',
    `type` VARCHAR(50) NOT NULL COMMENT '动作类型',
    `payload` JSON NOT NULL COMMENT '动作草稿快照',
    `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态(PENDING/CONFIRMED/REJECTED)',
    `result_id` BIGINT DEFAULT NULL COMMENT '确认后生成的讲座ID',
    `target_id` BIGINT DEFAULT NULL COMMENT '目标讲座ID(非创建动作)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_pending_action_user_status` (`user_id`, `status`, `created_time`),
    CONSTRAINT `fk_pending_action_user_id` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='待确认动作表';

-- ============================================================
-- 已有库升级语句（新装环境无需执行，建表语句已包含）
-- ============================================================
-- 2026-12-17：任务中心下线，agent_task 表已删除（已有库请按需执行）
-- DROP TABLE IF EXISTS `agent_task`;
-- 2026-12-21：消息表从未被业务代码使用（通知经 WebSocket + 邮件直发），已删除（已有库请按需执行）
-- DROP TABLE IF EXISTS `message_user`;
-- DROP TABLE IF EXISTS `message`;
-- 2026-12-21：签到改为定位签到，独立签到表 attendance 已删除（已有库请按需执行）
-- DROP TABLE IF EXISTS `attendance`;
-- 2026-12-21：推荐功能未落地，推荐记录表 recommendation_log 已删除（已有库请按需执行）
-- DROP TABLE IF EXISTS `recommendation_log`;
-- 2026-09-13：主动任务通用字段（已有库请按需执行）
-- ALTER TABLE `registration` ADD COLUMN `checkin_time` DATETIME DEFAULT NULL COMMENT '签到时间' AFTER `checkin_status`;
-- 2026-09-13：容量规划基础字段（已有库请按需执行）
-- ALTER TABLE `location` ADD COLUMN `school_name` VARCHAR(200) DEFAULT NULL COMMENT '所属学校名称' AFTER `name`;
-- ALTER TABLE `location` ADD COLUMN `capacity` INT NOT NULL DEFAULT 0 COMMENT '地点容量' AFTER `type`;
-- ALTER TABLE `user` ADD COLUMN `title` VARCHAR(100) DEFAULT NULL COMMENT '职称或头衔' AFTER `department_id`;
-- ALTER TABLE `user` ADD COLUMN `bio` TEXT DEFAULT NULL COMMENT '个人简介' AFTER `title`;
-- ALTER TABLE `school_profile` ADD COLUMN `profile_content` TEXT DEFAULT NULL COMMENT '办学定位、优势学科与学生群体画像' AFTER `school_name`;
-- CREATE TABLE `school_profile` (id BIGINT NOT NULL AUTO_INCREMENT, school_name VARCHAR(200) NOT NULL, profile_content TEXT DEFAULT NULL, min_room_capacity INT NOT NULL DEFAULT 0, max_room_capacity INT NOT NULL DEFAULT 0, created_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (id), UNIQUE KEY uk_school_profile_name (school_name));
-- 2026-09-13：讲座时长与教室冲突查询（已有库请按需执行）
-- ALTER TABLE `lecture` ADD COLUMN `duration_minutes` INT NOT NULL DEFAULT 120 COMMENT '讲座时长(分钟)' AFTER `lecture_time`;
-- ALTER TABLE `lecture` ADD INDEX `idx_lecture_location_time` (`location_id`, `lecture_time`);
-- ALTER TABLE `pending_action` ADD COLUMN `target_id` BIGINT DEFAULT NULL COMMENT '目标讲座ID(非创建动作)' AFTER `result_id`;
