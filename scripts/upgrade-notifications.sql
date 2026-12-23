-- Apply once to an existing local doc_center database to enable the in-app inbox.
CREATE TABLE IF NOT EXISTS `sys_notification` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `recipient_user_id` bigint NOT NULL COMMENT '收件用户ID',
  `event_key` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务事件幂等键',
  `event_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件类型',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '通知标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '通知摘要',
  `document_id` bigint NULL DEFAULT NULL COMMENT '关联文档ID（账号提醒为空）',
  `version_id` bigint NULL DEFAULT NULL COMMENT '关联版本ID（账号提醒为空）',
  `task_id` bigint NULL DEFAULT NULL COMMENT '关联审批任务ID',
  `created_by` bigint NULL DEFAULT NULL COMMENT '触发人ID',
  `read_at` datetime NULL DEFAULT NULL COMMENT '已读时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE INDEX `uk_sys_notification_recipient_event` (`recipient_user_id`, `event_key`),
  INDEX `idx_sys_notification_recipient_read_created` (`recipient_user_id`, `read_at`, `created_at` DESC),
  INDEX `idx_sys_notification_document` (`document_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内通知表';
