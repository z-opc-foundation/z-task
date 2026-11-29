-- =============================================================================
-- z-task 增量迁移脚本 (兼容 MySQL 5.7 / 8.0 旧版)
-- 不依赖 ADD COLUMN IF NOT EXISTS 语法 (MySQL 8.0.29+).
-- 业务方按需执行; 重复跑会报"列已存在"错误, 可忽略.
-- =============================================================================

-- 任务表 (拖拽 + 完成时间 + 看板)
ALTER TABLE `z_task_task`
    ADD COLUMN `list_id` BIGINT DEFAULT NULL COMMENT '当前列表ID (FK z_task_task_list.id)';
ALTER TABLE `z_task_task`
    ADD COLUMN `board_id` BIGINT DEFAULT NULL COMMENT '当前看板ID (FK z_task_board.id)';
ALTER TABLE `z_task_task`
    ADD COLUMN `position` VARCHAR(32) DEFAULT '0' COMMENT '拖拽排序位置';
ALTER TABLE `z_task_task`
    ADD COLUMN `completed_at` TIMESTAMP NULL DEFAULT NULL COMMENT '任务完成时间';
ALTER TABLE `z_task_task`
    ADD INDEX `idx_list_id` (`list_id`);
ALTER TABLE `z_task_task`
    ADD INDEX `idx_board_id` (`board_id`);

-- 项目表加归档时间
ALTER TABLE `z_task_project`
    ADD COLUMN `archived_at` TIMESTAMP NULL DEFAULT NULL COMMENT '项目归档时间';

-- 2026-11-29 全链路机制：大task↔产品task父子 + 产品绑定 + 全链路阶段
ALTER TABLE `z_task_task`
    ADD COLUMN `parent_task_id` BIGINT NULL DEFAULT NULL COMMENT '父任务ID (NULL=顶层; 大task↔产品task父子)';
ALTER TABLE `z_task_task`
    ADD COLUMN `product_code` VARCHAR(64) NULL DEFAULT NULL COMMENT '产品编码 (绑定 z-product; NULL=非产品级)';
ALTER TABLE `z_task_task`
    ADD COLUMN `phase` VARCHAR(32) NULL DEFAULT NULL COMMENT '全链路阶段: DESIGN|DEV|AI_DELIVERY|RELEASE|TEST';
ALTER TABLE `z_task_task`
    ADD INDEX `idx_parent_task_id` (`parent_task_id`);
ALTER TABLE `z_task_task`
    ADD INDEX `idx_product_code` (`product_code`);

-- 2026-11-29 RELEASE 发布审批闸门：任务挂 ctc 审批票 (先票后放行, 批准后清空)
ALTER TABLE `z_task_task`
    ADD COLUMN `release_ticket_id` VARCHAR(64) NULL DEFAULT NULL COMMENT '发布审批票UUID (ctc审批; 非空=RELEASE待审; 批准后清空)';
