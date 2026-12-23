-- Existing databases: run upgrade-notifications.sql first if sys_notification does not exist.
-- Repeatable; preserves all notification rows, unique indexes and read timestamps.
ALTER TABLE `sys_notification`
  MODIFY COLUMN `document_id` bigint NULL DEFAULT NULL COMMENT '关联文档ID（账号提醒为空）',
  MODIFY COLUMN `version_id` bigint NULL DEFAULT NULL COMMENT '关联版本ID（账号提醒为空）';
