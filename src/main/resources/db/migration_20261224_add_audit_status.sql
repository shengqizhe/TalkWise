-- ============================================================
-- 讲座审核流迁移脚本：lecture 表新增审核状态字段
-- 执行环境：university_lecture_management（现有库直接执行即可）
-- ============================================================

-- 1. 新增 audit_status 字段（历史数据默认 0：视为已通过，可直接发布）
ALTER TABLE `lecture`
    ADD COLUMN `audit_status` TINYINT NOT NULL DEFAULT 0
    COMMENT '审核状态(0:无需审核(历史数据,视为已通过) 1:待审核 2:审核通过)'
    AFTER `publish_status`;

-- 2. 存量已发布讲座统一标记为「审核通过」，保持语义一致
UPDATE `lecture` SET `audit_status` = 2 WHERE `publish_status` = 1;

-- 3. 存量未发布讲座标记为「审核通过(草稿)」，教师无需重新审核即可发布
--    如需让存量未发布讲座也走一遍审核，将下面这行的注释去掉即可
-- UPDATE `lecture` SET `audit_status` = 1 WHERE `publish_status` = 0 AND `status` = 1;

-- 4. 2026-12-24 二次调整：驳回不删除讲座，改为标记「已驳回(3)」状态，教师可重新提交审核
ALTER TABLE `lecture`
    MODIFY COLUMN `audit_status` TINYINT NOT NULL DEFAULT 0
    COMMENT '审核状态(0:无需审核(历史数据,视为已通过) 1:待审核 2:审核通过 3:已驳回)';
