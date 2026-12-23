/*
 Navicat Premium Data Transfer

 Source Server         : 敏工腾讯云MySQL
 Source Server Type    : MySQL
 Source Server Version : 80411
 Source Host           : 124.221.113.136:3306
 Source Schema         : doc_center

 Target Server Type    : MySQL
 Target Server Version : 80411
 File Encoding         : 65001

 Date: 24/09/2026 12:53:50
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for doc_access_log
-- ----------------------------
DROP TABLE IF EXISTS `doc_access_log`;
CREATE TABLE `doc_access_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `document_id` bigint NOT NULL COMMENT '文档ID',
  `version_id` bigint NULL DEFAULT NULL COMMENT '版本ID，可为空，表示访问的是文档主信息',
  `access_type` tinyint NOT NULL COMMENT '访问类型：1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本',
  `operator_user_id` bigint NOT NULL COMMENT '操作人用户ID',
  `operator_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `ip` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端IP地址',
  `result_status` tinyint NOT NULL DEFAULT 1 COMMENT '访问结果：1成功 0失败',
  `fail_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_doc_access_log_document_user`(`document_id` ASC, `operator_user_id` ASC) USING BTREE,
  INDEX `idx_doc_access_log_version_id`(`version_id` ASC) USING BTREE,
  INDEX `idx_doc_access_log_access_type`(`access_type` ASC) USING BTREE,
  INDEX `idx_doc_access_log_result_status`(`result_status` ASC) USING BTREE,
  INDEX `idx_doc_access_log_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 29 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档访问日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_category
-- ----------------------------
DROP TABLE IF EXISTS `doc_category`;
CREATE TABLE `doc_category`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '父分类ID，0表示根分类',
  `category_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类名称',
  `category_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类编码',
  `version_rule_id` bigint NULL DEFAULT NULL COMMENT '默认版本号规则ID',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类描述',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '分类状态：1启用 0停用',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号，越小越靠前',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_category_category_code`(`category_code` ASC) USING BTREE,
  INDEX `idx_doc_category_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_doc_category_version_rule_id`(`version_rule_id` ASC) USING BTREE,
  INDEX `idx_doc_category_status`(`status` ASC) USING BTREE,
  INDEX `idx_doc_category_sort_no`(`sort_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 10 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档分类表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_category_field
-- ----------------------------
DROP TABLE IF EXISTS `doc_category_field`;
CREATE TABLE `doc_category_field`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `category_id` bigint NOT NULL COMMENT '字段定义分类ID，也是继承起点',
  `field_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '字段编码，全局唯一，创建后不可修改',
  `field_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '字段名称',
  `field_type` tinyint NOT NULL COMMENT '字段类型：1文本 2数字 3日期 4下拉 5布尔',
  `is_required` tinyint NOT NULL DEFAULT 0 COMMENT '是否必填：1是 0否',
  `is_searchable` tinyint NOT NULL DEFAULT 1 COMMENT '是否支持搜索：1是 0否',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '同一来源分类内排序号，越小越靠前',
  `options_json` json NULL COMMENT '下拉选项JSON，field_type=4时使用',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '字段状态：1启用 0停用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_category_field_code`(`field_code` ASC) USING BTREE,
  INDEX `idx_doc_category_field_category_sort`(`category_id` ASC, `sort_no` ASC, `id` ASC) USING BTREE,
  INDEX `idx_doc_category_field_status`(`status` ASC) USING BTREE,
  INDEX `idx_doc_category_field_field_type`(`field_type` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档分类自定义字段定义表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_change_log
-- ----------------------------
DROP TABLE IF EXISTS `doc_change_log`;
CREATE TABLE `doc_change_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `document_id` bigint NOT NULL COMMENT '文档ID',
  `version_id` bigint NULL DEFAULT NULL COMMENT '版本ID，可为空',
  `change_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '变更类型，如CREATE_DOC、UPDATE_META、UPLOAD_VERSION、PUBLISH、VOID、ROLLBACK、SUBMIT_APPROVAL、APPROVE、REJECT',
  `before_json` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '变更前数据快照JSON',
  `after_json` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '变更后数据快照JSON',
  `change_summary` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '变更说明',
  `operator_user_id` bigint NOT NULL COMMENT '操作人用户ID',
  `operator_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_doc_change_log_document_change_type`(`document_id` ASC, `change_type` ASC) USING BTREE,
  INDEX `idx_doc_change_log_version_id`(`version_id` ASC) USING BTREE,
  INDEX `idx_doc_change_log_operator_user_id`(`operator_user_id` ASC) USING BTREE,
  INDEX `idx_doc_change_log_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 183 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档变更日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_document
-- ----------------------------
DROP TABLE IF EXISTS `doc_document`;
CREATE TABLE `doc_document`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `doc_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文档编号，全局唯一',
  `doc_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文档名称',
  `drawing_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '图号',
  `parent_document_id` bigint NULL DEFAULT NULL COMMENT '父级文档ID，仅用于资料关联',
  `category_id` bigint NOT NULL COMMENT '文档分类ID',
  `dept_id` bigint NULL DEFAULT NULL COMMENT '归属部门ID',
  `owner_user_id` bigint NULL DEFAULT NULL COMMENT '文档负责人用户ID',
  `version_rule_id` bigint NULL DEFAULT NULL COMMENT '文档级版本号规则ID，空表示继承分类默认规则',
  `access_policy` tinyint NOT NULL DEFAULT 2 COMMENT '访问策略：1公开 2继承分类权限 3自定义权限',
  `keywords` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关键字，多个关键字可用逗号分隔',
  `confidentiality_level` tinyint NOT NULL DEFAULT 1 COMMENT '密级：1普通 2内部 3受限 4机密',
  `control_level` tinyint NOT NULL DEFAULT 1 COMMENT '受控级别：1非受控 2受控',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '文档状态：1草稿 2待审核 3已发布 4已作废 5已归档',
  `lock_status` tinyint NOT NULL DEFAULT 0 COMMENT '外部使用锁定状态：0未锁定 1已锁定',
  `current_version_id` bigint NULL DEFAULT NULL COMMENT '当前生效版本ID',
  `latest_version_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '当前版本号，便于列表直接显示',
  `effective_date` datetime NULL DEFAULT NULL COMMENT '文档生效时间',
  `expiry_date` datetime NULL DEFAULT NULL COMMENT '文档失效时间',
  `source_type` tinyint NOT NULL DEFAULT 1 COMMENT '来源类型：1内部文件 2外来文件',
  `description` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文档描述',
  `version` bigint NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_document_doc_no`(`doc_no` ASC) USING BTREE,
  INDEX `idx_doc_document_category_status`(`category_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_doc_document_dept_status`(`dept_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_doc_document_owner_user_id`(`owner_user_id` ASC) USING BTREE,
  INDEX `idx_doc_document_version_rule_id`(`version_rule_id` ASC) USING BTREE,
  INDEX `idx_doc_document_access_policy`(`access_policy` ASC) USING BTREE,
  INDEX `idx_doc_document_current_version_id`(`current_version_id` ASC) USING BTREE,
  INDEX `idx_doc_document_created_by`(`created_by` ASC) USING BTREE,
  INDEX `idx_doc_document_effective_date`(`effective_date` ASC) USING BTREE,
  INDEX `idx_doc_document_expiry_date`(`expiry_date` ASC) USING BTREE,
  INDEX `idx_doc_document_created_at`(`created_at` ASC) USING BTREE,
  INDEX `idx_doc_document_doc_name`(`doc_name` ASC) USING BTREE,
  INDEX `idx_doc_document_drawing_no`(`drawing_no` ASC) USING BTREE,
  INDEX `idx_doc_document_parent_id`(`parent_document_id` ASC) USING BTREE,
  CONSTRAINT `fk_doc_document_parent` FOREIGN KEY (`parent_document_id`) REFERENCES `doc_document` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 29 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档主表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_document_ext
-- ----------------------------
DROP TABLE IF EXISTS `doc_document_ext`;
CREATE TABLE `doc_document_ext`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `document_id` bigint NOT NULL COMMENT '文档ID',
  `field_id` bigint NOT NULL COMMENT '分类自定义字段ID',
  `field_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '字段值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_document_ext_document_field`(`document_id` ASC, `field_id` ASC) USING BTREE,
  INDEX `idx_doc_document_ext_document_id`(`document_id` ASC) USING BTREE,
  INDEX `idx_doc_document_ext_field_document`(`field_id` ASC, `document_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档扩展属性值表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_document_tag
-- ----------------------------
DROP TABLE IF EXISTS `doc_document_tag`;
CREATE TABLE `doc_document_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `document_id` bigint NOT NULL COMMENT '文档ID',
  `tag_id` bigint NOT NULL COMMENT '标签ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_document_tag_document_tag`(`document_id` ASC, `tag_id` ASC) USING BTREE,
  INDEX `idx_doc_document_tag_document_id`(`document_id` ASC) USING BTREE,
  INDEX `idx_doc_document_tag_tag_id`(`tag_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档标签关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_file_object
-- ----------------------------
DROP TABLE IF EXISTS `doc_file_object`;
CREATE TABLE `doc_file_object`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `bucket_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'MinIO桶名称',
  `object_key` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '对象存储路径Key',
  `original_file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户上传时的原始文件名',
  `stored_file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统存储文件名，UUID+小写扩展名',
  `file_ext` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '文件后缀名，小写，不带点',
  `content_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件MIME类型',
  `file_size` bigint NOT NULL DEFAULT 0 COMMENT '文件大小，单位字节',
  `file_md5` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件MD5摘要',
  `file_sha256` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件SHA256摘要',
  `upload_status` tinyint NOT NULL DEFAULT 1 COMMENT '上传状态：1成功 0失败',
  `storage_type` tinyint NOT NULL DEFAULT 1 COMMENT '存储类型：1MinIO',
  `created_by` bigint NULL DEFAULT NULL COMMENT '上传人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_file_object_object_key`(`object_key` ASC) USING BTREE,
  INDEX `idx_doc_file_object_bucket_name`(`bucket_name` ASC) USING BTREE,
  INDEX `idx_doc_file_object_upload_status`(`upload_status` ASC) USING BTREE,
  INDEX `idx_doc_file_object_storage_type`(`storage_type` ASC) USING BTREE,
  INDEX `idx_doc_file_object_file_md5`(`file_md5` ASC) USING BTREE,
  INDEX `idx_doc_file_object_file_sha256`(`file_sha256` ASC) USING BTREE,
  INDEX `idx_doc_file_object_created_by`(`created_by` ASC) USING BTREE,
  INDEX `idx_doc_file_object_created_at`(`created_at` ASC) USING BTREE,
  INDEX `idx_doc_file_object_object_key_prefix`(`object_key`(255) ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 39 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文件对象表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_permission_rule
-- ----------------------------
DROP TABLE IF EXISTS `doc_permission_rule`;
CREATE TABLE `doc_permission_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `target_type` tinyint NOT NULL COMMENT '目标类型：1分类 2文档',
  `target_id` bigint NOT NULL COMMENT '目标ID，分类ID或文档ID',
  `subject_type` tinyint NOT NULL COMMENT '主体类型：1角色 2部门 3用户',
  `subject_id` bigint NOT NULL COMMENT '主体ID，角色ID/部门ID/用户ID',
  `can_view` tinyint NOT NULL DEFAULT 1 COMMENT '是否可查看：1是 0否',
  `can_download` tinyint NOT NULL DEFAULT 0 COMMENT '是否可下载：1是 0否',
  `can_upload_version` tinyint NOT NULL DEFAULT 0 COMMENT '是否可上传新版本：1是 0否',
  `can_edit_meta` tinyint NOT NULL DEFAULT 0 COMMENT '是否可编辑文档元数据：1是 0否',
  `can_publish` tinyint NOT NULL DEFAULT 0 COMMENT '是否可发布：1是 0否',
  `can_approve` tinyint NOT NULL DEFAULT 0 COMMENT '是否可审核：1是 0否',
  `can_void` tinyint NOT NULL DEFAULT 0 COMMENT '是否可作废：1是 0否',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_permission_rule_target_subject`(`target_type` ASC, `target_id` ASC, `subject_type` ASC, `subject_id` ASC) USING BTREE,
  INDEX `idx_doc_permission_rule_target`(`target_type` ASC, `target_id` ASC) USING BTREE,
  INDEX `idx_doc_permission_rule_subject`(`subject_type` ASC, `subject_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档权限规则表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_tag
-- ----------------------------
DROP TABLE IF EXISTS `doc_tag`;
CREATE TABLE `doc_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tag_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签名称',
  `color` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签颜色值，可存十六进制或主题色名称',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_tag_tag_name`(`tag_name` ASC) USING BTREE,
  INDEX `idx_doc_tag_created_by`(`created_by` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档标签表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_version
-- ----------------------------
DROP TABLE IF EXISTS `doc_version`;
CREATE TABLE `doc_version`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `document_id` bigint NOT NULL COMMENT '所属文档ID',
  `version_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '版本号，如A、AA、1.0、2.1、20260423-001',
  `version_seq` int NOT NULL COMMENT '版本序号，用于排序，通常递增',
  `version_type` tinyint NOT NULL DEFAULT 1 COMMENT '版本类型：1初版 2修订版 3回滚生成版',
  `change_summary` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '本次版本变更说明',
  `file_id` bigint NULL DEFAULT NULL COMMENT '主文件对象ID，上传成功后回填',
  `preview_file_id` bigint NULL DEFAULT NULL COMMENT '预览文件对象ID，可为空',
  `file_upload_status` tinyint NOT NULL DEFAULT 0 COMMENT '文件上传状态：0待上传 1上传中 2上传成功 3上传失败',
  `file_upload_error` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件上传失败原因',
  `file_uploaded_at` datetime NULL DEFAULT NULL COMMENT '文件上传成功时间',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '版本状态：1草稿 2待审核 3已发布 4已驳回 5已作废',
  `is_current` tinyint NOT NULL DEFAULT 0 COMMENT '是否当前版本：1是 0否',
  `publish_time` datetime NULL DEFAULT NULL COMMENT '发布时间',
  `published_by` bigint NULL DEFAULT NULL COMMENT '发布人ID',
  `approval_status` tinyint NOT NULL DEFAULT 0 COMMENT '审批状态：0无需审批 1待审批 2审批通过 3审批驳回',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_version_document_version_no`(`document_id` ASC, `version_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_doc_version_document_version_seq`(`document_id` ASC, `version_seq` ASC) USING BTREE,
  INDEX `idx_doc_version_document_current`(`document_id` ASC, `is_current` ASC) USING BTREE,
  INDEX `idx_doc_version_document_status`(`document_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_doc_version_file_id`(`file_id` ASC) USING BTREE,
  INDEX `idx_doc_version_preview_file_id`(`preview_file_id` ASC) USING BTREE,
  INDEX `idx_doc_version_publish_time`(`publish_time` ASC) USING BTREE,
  INDEX `idx_doc_version_published_by`(`published_by` ASC) USING BTREE,
  INDEX `idx_doc_version_approval_status`(`approval_status` ASC) USING BTREE,
  INDEX `idx_doc_version_created_at`(`created_at` ASC) USING BTREE,
  INDEX `idx_doc_version_file_upload_status`(`file_upload_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 33 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档版本表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for doc_version_rule
-- ----------------------------
DROP TABLE IF EXISTS `doc_version_rule`;
CREATE TABLE `doc_version_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `rule_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则名称',
  `rule_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则编码，系统内唯一',
  `rule_type` tinyint NOT NULL COMMENT '规则类型：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留',
  `format_pattern` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '格式模式，如YYYYMMDD-{SEQ:3}、V{MAJOR}.{MINOR}',
  `regex_pattern` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '版本号校验正则',
  `initial_version` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '初始版本号，如A、1.0、20240101-001',
  `seq_length` int NOT NULL DEFAULT 3 COMMENT '流水号位数，仅日期流水等规则可用',
  `date_pattern` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '日期格式，如yyyyMMdd、yyyy-MM-dd',
  `allow_manual_input` tinyint NOT NULL DEFAULT 0 COMMENT '是否允许手工输入：1允许 0不允许',
  `allow_major_increment` tinyint NOT NULL DEFAULT 0 COMMENT '是否支持主版本升级：1支持 0不支持',
  `allow_minor_increment` tinyint NOT NULL DEFAULT 0 COMMENT '是否支持次版本升级：1支持 0不支持',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '规则说明',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号，越小越靠前',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_version_rule_rule_code`(`rule_code` ASC) USING BTREE,
  INDEX `idx_doc_version_rule_rule_type`(`rule_type` ASC) USING BTREE,
  INDEX `idx_doc_version_rule_status`(`status` ASC) USING BTREE,
  INDEX `idx_doc_version_rule_sort_no`(`sort_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文档版本号规则表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for int_erp_sync_error
-- ----------------------------
DROP TABLE IF EXISTS `int_erp_sync_error`;
CREATE TABLE `int_erp_sync_error`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `run_id` bigint NOT NULL,
  `object_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'TASK/ITEM/ROUTE/ROUTE_DETAIL',
  `error_stage` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ERP_READ/DATA_VALIDATE/MYSQL_WRITE/TASK_EXECUTE',
  `biz_key` json NULL,
  `error_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `error_message` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `source_data_json` json NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_int_erp_sync_error_run`(`run_id` ASC) USING BTREE,
  INDEX `idx_int_erp_sync_error_object_time`(`object_type` ASC, `created_at` ASC) USING BTREE,
  INDEX `idx_int_erp_sync_error_stage_time`(`error_stage` ASC, `created_at` ASC) USING BTREE,
  INDEX `idx_int_erp_sync_error_code`(`error_code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2505 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ERP同步异常记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for int_erp_sync_run
-- ----------------------------
DROP TABLE IF EXISTS `int_erp_sync_run`;
CREATE TABLE `int_erp_sync_run`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `run_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '同步运行编号',
  `sync_scope` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'ITEM/ROUTE',
  `sync_mode` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'FULL/TARGETED',
  `target_params` json NULL COMMENT '指定同步参数快照',
  `status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'RUNNING/SUCCESS/PARTIAL_SUCCESS/FAILED',
  `started_at` datetime NOT NULL,
  `finished_at` datetime NULL DEFAULT NULL,
  `read_count` bigint NOT NULL DEFAULT 0,
  `success_count` bigint NOT NULL DEFAULT 0,
  `failure_count` bigint NOT NULL DEFAULT 0,
  `detail_read_count` bigint NOT NULL DEFAULT 0,
  `error_message` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `created_by` bigint NULL DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_int_erp_sync_run_no`(`run_no` ASC) USING BTREE,
  INDEX `idx_int_erp_sync_run_scope_status`(`sync_scope` ASC, `status` ASC) USING BTREE,
  INDEX `idx_int_erp_sync_run_started_at`(`started_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 59 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ERP同步运行记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for mfg_item
-- ----------------------------
DROP TABLE IF EXISTS `mfg_item`;
CREATE TABLE `mfg_item`  (
  `item_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `item_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `item_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `item_spec` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `remark` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `synced_at` datetime NOT NULL,
  `last_seen_run_id` bigint NOT NULL,
  PRIMARY KEY (`item_id`) USING BTREE,
  UNIQUE INDEX `uk_mfg_item_code`(`item_code` ASC) USING BTREE,
  INDEX `idx_mfg_item_name`(`item_name` ASC) USING BTREE,
  INDEX `idx_mfg_item_synced_at`(`synced_at` ASC) USING BTREE,
  INDEX `idx_mfg_item_last_seen_run`(`last_seen_run_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ERP品号缓存' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for mfg_item_document
-- ----------------------------
DROP TABLE IF EXISTS `mfg_item_document`;
CREATE TABLE `mfg_item_document`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `item_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `document_id` bigint NOT NULL,
  `is_primary` tinyint NOT NULL DEFAULT 0,
  `sort_no` int NOT NULL DEFAULT 0,
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `created_by` bigint NULL DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_by` bigint NULL DEFAULT NULL,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_mfg_item_document`(`item_id` ASC, `document_id` ASC) USING BTREE,
  INDEX `idx_mfg_item_document_doc`(`document_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 19 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '品号资料关系' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for mfg_process_document
-- ----------------------------
DROP TABLE IF EXISTS `mfg_process_document`;
CREATE TABLE `mfg_process_document`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `item_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `route_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `process_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `operation_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `document_id` bigint NOT NULL,
  `is_primary` tinyint NOT NULL DEFAULT 0,
  `sort_no` int NOT NULL DEFAULT 0,
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `created_by` bigint NULL DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_by` bigint NULL DEFAULT NULL,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_mfg_process_document`(`item_id` ASC, `route_code` ASC, `process_code` ASC, `operation_no` ASC, `document_id` ASC) USING BTREE,
  INDEX `idx_mfg_process_document_process`(`item_id` ASC, `route_code` ASC, `process_code` ASC, `operation_no` ASC) USING BTREE,
  INDEX `idx_mfg_process_document_doc`(`document_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 43 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '工艺资料关系' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for mfg_process_route
-- ----------------------------
DROP TABLE IF EXISTS `mfg_process_route`;
CREATE TABLE `mfg_process_route`  (
  `route_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `item_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `route_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `route_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `remark` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `linear_routing` int NULL DEFAULT NULL,
  `synced_at` datetime NOT NULL,
  `last_seen_run_id` bigint NOT NULL,
  PRIMARY KEY (`route_id`) USING BTREE,
  UNIQUE INDEX `uk_mfg_process_route_item_code`(`item_id` ASC, `route_code` ASC) USING BTREE,
  INDEX `idx_mfg_process_route_code`(`route_code` ASC) USING BTREE,
  INDEX `idx_mfg_process_route_synced_at`(`synced_at` ASC) USING BTREE,
  INDEX `idx_mfg_process_route_last_seen_run`(`last_seen_run_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ERP产品工艺路线缓存' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for mfg_process_route_detail
-- ----------------------------
DROP TABLE IF EXISTS `mfg_process_route_detail`;
CREATE TABLE `mfg_process_route_detail`  (
  `detail_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `route_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `item_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `operation_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `seq` int NOT NULL,
  `process_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `process_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `process_desc` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `machine_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `machine_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `synced_at` datetime NOT NULL,
  `last_seen_run_id` bigint NOT NULL,
  PRIMARY KEY (`detail_id`) USING BTREE,
  UNIQUE INDEX `uk_mfg_route_detail_operation`(`route_id` ASC, `operation_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_mfg_route_detail_seq`(`route_id` ASC, `seq` ASC) USING BTREE,
  INDEX `idx_mfg_route_detail_route`(`route_id` ASC) USING BTREE,
  INDEX `idx_mfg_route_detail_item`(`item_id` ASC) USING BTREE,
  INDEX `idx_mfg_route_detail_synced_at`(`synced_at` ASC) USING BTREE,
  INDEX `idx_mfg_route_detail_last_seen_run`(`last_seen_run_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'ERP产品工艺路线明细缓存' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_config
-- ----------------------------
DROP TABLE IF EXISTS `sys_config`;
CREATE TABLE `sys_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `config_key` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置键',
  `config_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置名称',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置值',
  `value_type` tinyint NOT NULL DEFAULT 1 COMMENT '值类型：1字符串 2数字 3布尔 4JSON',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '配置状态：1启用 0停用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_config_config_key`(`config_key` ASC) USING BTREE,
  INDEX `idx_sys_config_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 13 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统配置表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_dept
-- ----------------------------
DROP TABLE IF EXISTS `sys_dept`;
CREATE TABLE `sys_dept`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '父部门ID，0表示根节点',
  `dept_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部门名称',
  `dept_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '部门编码',
  `leader_user_id` bigint NULL DEFAULT NULL COMMENT '部门负责人用户ID',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号，越小越靠前',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '部门状态：1启用 0停用',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_dept_dept_code`(`dept_code` ASC) USING BTREE,
  INDEX `idx_sys_dept_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_sys_dept_leader_user_id`(`leader_user_id` ASC) USING BTREE,
  INDEX `idx_sys_dept_status`(`status` ASC) USING BTREE,
  INDEX `idx_sys_dept_sort_no`(`sort_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统部门表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_login_log
-- ----------------------------
DROP TABLE IF EXISTS `sys_login_log`;
CREATE TABLE `sys_login_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID，登录失败时可为空',
  `username` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '登录账号',
  `ip` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端IP地址',
  `user_agent` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端User-Agent',
  `login_result` tinyint NOT NULL COMMENT '登录结果：1成功 0失败',
  `fail_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '失败原因',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_sys_login_log_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sys_login_log_username`(`username` ASC) USING BTREE,
  INDEX `idx_sys_login_log_login_result`(`login_result` ASC) USING BTREE,
  INDEX `idx_sys_login_log_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 106 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统登录日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_menu
-- ----------------------------
DROP TABLE IF EXISTS `sys_menu`;
CREATE TABLE `sys_menu`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '父级菜单ID，0表示根节点',
  `menu_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单或按钮名称',
  `menu_type` tinyint NOT NULL COMMENT '菜单类型：1目录 2菜单 3按钮 4接口',
  `path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '前端路由路径',
  `component` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '前端组件路径',
  `permission_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权限标识编码',
  `icon` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '图标',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号，越小越靠前',
  `visible` tinyint NOT NULL DEFAULT 1 COMMENT '是否可见：1可见 0隐藏',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '菜单状态：1启用 0停用',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_menu_permission_code`(`permission_code` ASC) USING BTREE,
  INDEX `idx_sys_menu_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_sys_menu_menu_type`(`menu_type` ASC) USING BTREE,
  INDEX `idx_sys_menu_status`(`status` ASC) USING BTREE,
  INDEX `idx_sys_menu_visible`(`visible` ASC) USING BTREE,
  INDEX `idx_sys_menu_sort_no`(`sort_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3127 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统菜单权限表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_oper_log
-- ----------------------------
DROP TABLE IF EXISTS `sys_oper_log`;
CREATE TABLE `sys_oper_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `module_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '所属模块名称，如DOCUMENT、SYSTEM、WORKFLOW',
  `biz_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型，如INSERT、UPDATE、DELETE、PUBLISH、DOWNLOAD、APPROVE',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '业务对象ID',
  `operator_user_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `request_uri` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求URI',
  `request_method` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'HTTP请求方法',
  `request_param` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '请求参数JSON',
  `response_data` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '响应数据JSON',
  `operation_result` tinyint NOT NULL DEFAULT 1 COMMENT '操作结果：1成功 0失败',
  `error_msg` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误信息',
  `ip` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端IP地址',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_sys_oper_log_module_biz`(`module_name` ASC, `biz_type` ASC, `biz_id` ASC) USING BTREE,
  INDEX `idx_sys_oper_log_operator_user_id`(`operator_user_id` ASC) USING BTREE,
  INDEX `idx_sys_oper_log_operation_result`(`operation_result` ASC) USING BTREE,
  INDEX `idx_sys_oper_log_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 366 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统操作日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_role
-- ----------------------------
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `role_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色名称',
  `role_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色编码',
  `data_scope` tinyint NOT NULL DEFAULT 1 COMMENT '数据权限范围：1本人 2本部门 3本部门及下级 4全部 5自定义部门',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '角色状态：1启用 0停用',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_role_role_code`(`role_code` ASC) USING BTREE,
  INDEX `idx_sys_role_status`(`status` ASC) USING BTREE,
  INDEX `idx_sys_role_data_scope`(`data_scope` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统角色表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_role_dept_scope
-- ----------------------------
DROP TABLE IF EXISTS `sys_role_dept_scope`;
CREATE TABLE `sys_role_dept_scope`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `dept_id` bigint NOT NULL COMMENT '部门ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_role_dept_scope_role_dept`(`role_id` ASC, `dept_id` ASC) USING BTREE,
  INDEX `idx_sys_role_dept_scope_role_id`(`role_id` ASC) USING BTREE,
  INDEX `idx_sys_role_dept_scope_dept_id`(`dept_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色自定义部门数据权限表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_role_menu
-- ----------------------------
DROP TABLE IF EXISTS `sys_role_menu`;
CREATE TABLE `sys_role_menu`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_role_menu_role_menu`(`role_id` ASC, `menu_id` ASC) USING BTREE,
  INDEX `idx_sys_role_menu_role_id`(`role_id` ASC) USING BTREE,
  INDEX `idx_sys_role_menu_menu_id`(`menu_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 384 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色菜单关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_user
-- ----------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `wecom_user_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '企业微信userid',
  `dingtalk_user_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '钉钉userid',
  `wecom_user_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '企业微信用户名称快照',
  `dingtalk_user_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '钉钉用户名称快照',
  `username` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '登录账号',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '密码密文',
  `real_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '真实姓名',
  `mobile` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号',
  `email` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邮箱',
  `dept_id` bigint NULL DEFAULT NULL COMMENT '所属部门ID',
  `job_title` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '岗位/职务',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '用户状态：1启用 0停用',
  `is_admin` tinyint NOT NULL DEFAULT 0 COMMENT '是否系统超管：1是 0否',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_user_username`(`username` ASC) USING BTREE,
  UNIQUE INDEX `uk_sys_user_wecom_user_id`(`wecom_user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_sys_user_dingtalk_user_id`(`dingtalk_user_id` ASC) USING BTREE,
  INDEX `idx_sys_user_dept_id`(`dept_id` ASC) USING BTREE,
  INDEX `idx_sys_user_status`(`status` ASC) USING BTREE,
  INDEX `idx_sys_user_mobile`(`mobile` ASC) USING BTREE,
  INDEX `idx_sys_user_email`(`email` ASC) USING BTREE,
  INDEX `idx_sys_user_created_at`(`created_at` ASC) USING BTREE,
  INDEX `idx_sys_user_wecom_user_name`(`wecom_user_name` ASC) USING BTREE,
  INDEX `idx_sys_user_dingtalk_user_name`(`dingtalk_user_name` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 17 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统用户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_user_role
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_role`;
CREATE TABLE `sys_user_role`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_user_role_user_role`(`user_id` ASC, `role_id` ASC) USING BTREE,
  INDEX `idx_sys_user_role_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sys_user_role_role_id`(`role_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 23 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户角色关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_notification
-- ----------------------------
DROP TABLE IF EXISTS `sys_notification`;
CREATE TABLE `sys_notification`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `recipient_user_id` bigint NOT NULL COMMENT '收件用户ID',
  `event_key` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务事件幂等键',
  `event_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件类型：APPROVAL_SUBMITTED/APPROVAL_DECIDED/DOCUMENT_PUBLISHED',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '通知标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '通知摘要（审批意见等）',
  `document_id` bigint NULL DEFAULT NULL COMMENT '关联文档ID（账号提醒为空）',
  `version_id` bigint NULL DEFAULT NULL COMMENT '关联版本ID（账号提醒为空）',
  `task_id` bigint NULL DEFAULT NULL COMMENT '关联审批任务ID',
  `created_by` bigint NULL DEFAULT NULL COMMENT '触发人ID',
  `read_at` datetime NULL DEFAULT NULL COMMENT '已读时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_notification_recipient_event`(`recipient_user_id` ASC, `event_key` ASC) USING BTREE,
  INDEX `idx_sys_notification_recipient_read_created`(`recipient_user_id` ASC, `read_at` ASC, `created_at` DESC) USING BTREE,
  INDEX `idx_sys_notification_document`(`document_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '站内通知表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for wf_approval_event
-- ----------------------------
DROP TABLE IF EXISTS `wf_approval_event`;
CREATE TABLE `wf_approval_event`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `provider_type` tinyint NOT NULL COMMENT '审核提供方：2企业微信 3钉钉',
  `event_key` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件幂等KEY，可由平台事件ID或报文摘要生成',
  `event_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '事件类型',
  `business_record_id` bigint NULL DEFAULT NULL COMMENT '业务审核主记录ID',
  `approval_instance_id` bigint NULL DEFAULT NULL COMMENT '审核实例ID',
  `external_instance_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部审批实例ID',
  `external_task_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部审批任务ID',
  `external_status` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部状态',
  `raw_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '原始回调报文JSON字符串，不使用json类型',
  `decrypt_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '解密后的回调报文JSON字符串，不使用json类型',
  `detail_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '回调后主动查询到的平台详情JSON字符串，不使用json类型',
  `process_status` tinyint NOT NULL DEFAULT 1 COMMENT '处理状态：1待处理 2处理中 3处理成功 4处理失败 5已忽略',
  `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数',
  `next_retry_at` datetime NULL DEFAULT NULL COMMENT '下次重试时间',
  `error_message` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误信息',
  `received_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '接收时间',
  `processed_at` datetime NULL DEFAULT NULL COMMENT '处理完成时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_wf_approval_event_event_key`(`event_key` ASC) USING BTREE,
  INDEX `idx_wf_approval_event_provider_type`(`provider_type` ASC) USING BTREE,
  INDEX `idx_wf_approval_event_external_instance_id`(`external_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_event_approval_instance_id`(`approval_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_event_process_status`(`process_status` ASC) USING BTREE,
  INDEX `idx_wf_approval_event_next_retry_at`(`next_retry_at` ASC) USING BTREE,
  INDEX `idx_wf_approval_event_received_at`(`received_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '外部审批平台回调事件表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for wf_approval_instance
-- ----------------------------
DROP TABLE IF EXISTS `wf_approval_instance`;
CREATE TABLE `wf_approval_instance`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `business_record_id` bigint NOT NULL COMMENT '业务审核主记录ID',
  `instance_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '系统内部审核实例编号',
  `request_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发起审核幂等请求ID',
  `approval_mode` tinyint NOT NULL COMMENT '审核模式：1本地审核 2外部审批平台 3免审直发',
  `provider_type` tinyint NOT NULL COMMENT '审核提供方：1本地 2企业微信 3钉钉',
  `provider_config_id` bigint NULL DEFAULT NULL COMMENT '平台配置ID，外部审批时使用',
  `external_instance_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部审批实例ID，如企微sp_no、钉钉processInstanceId',
  `external_business_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部业务ID或第三方业务单号',
  `external_template_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部审批模板ID，如企微template_id、钉钉processCode',
  `external_status` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部原始状态值',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '审核实例状态：1待提交 2提交中 3审核中 4已通过 5已驳回 6已撤回 7已关闭 8异常',
  `submit_status` tinyint NOT NULL DEFAULT 1 COMMENT '提交状态：1未提交 2提交中 3提交成功 4提交失败',
  `starter_user_id` bigint NOT NULL COMMENT '发起人ID',
  `starter_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起人姓名',
  `starter_platform_user_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起人在平台侧的userid',
  `current_approver_ids` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '当前审核人本地ID列表，逗号分隔，仅摘要展示',
  `current_approver_names` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '当前审核人姓名列表，逗号分隔，仅摘要展示',
  `current_platform_approver_ids` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '当前审核人平台userid列表，逗号分隔，仅摘要展示',
  `final_approver_id` bigint NULL DEFAULT NULL COMMENT '最终处理人ID',
  `final_approver_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最终处理人姓名',
  `final_platform_approver_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最终处理人平台userid',
  `start_reason` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起说明',
  `approval_comment` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最终审核意见摘要',
  `error_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误码',
  `error_message` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误信息',
  `submit_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '提交到审批平台的请求报文JSON字符串，不使用json类型',
  `submit_response_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '审批平台提交响应JSON字符串，不使用json类型',
  `detail_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '最近一次查询到的平台详情JSON字符串，不使用json类型',
  `callback_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '最后一次回调报文JSON字符串，不使用json类型',
  `config_snapshot_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '发起时平台配置快照JSON字符串，不使用json类型',
  `extend_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '扩展字段JSON字符串，不使用json类型',
  `started_at` datetime NULL DEFAULT NULL COMMENT '提交审核时间',
  `finished_at` datetime NULL DEFAULT NULL COMMENT '审核结束时间',
  `last_sync_at` datetime NULL DEFAULT NULL COMMENT '最后同步时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_wf_approval_instance_no`(`instance_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_wf_approval_instance_request_id`(`request_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_wf_approval_instance_provider_external`(`provider_type` ASC, `external_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_business_record_id`(`business_record_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_provider_type`(`provider_type` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_provider_config_id`(`provider_config_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_status`(`status` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_submit_status`(`submit_status` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_starter_user_id`(`starter_user_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_external_instance_id`(`external_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_started_at`(`started_at` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_finished_at`(`finished_at` ASC) USING BTREE,
  INDEX `idx_wf_approval_instance_last_sync_at`(`last_sync_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 32 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审核实例表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for wf_approval_log
-- ----------------------------
DROP TABLE IF EXISTS `wf_approval_log`;
CREATE TABLE `wf_approval_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `business_record_id` bigint NOT NULL COMMENT '业务审核主记录ID',
  `approval_instance_id` bigint NULL DEFAULT NULL COMMENT '审核实例ID',
  `approval_task_id` bigint NULL DEFAULT NULL COMMENT '审核任务ID',
  `action_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '动作类型，如CREATE、SUBMIT、APPROVE、REJECT、RECALL、CALLBACK、SYNC、CLOSE、ERROR',
  `action_source` tinyint NOT NULL DEFAULT 1 COMMENT '动作来源：1系统内部 2人工操作 3外部平台回调 4定时同步',
  `operator_type` tinyint NOT NULL DEFAULT 1 COMMENT '操作人类型：1用户 2系统 3平台',
  `operator_user_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `operator_platform_user_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '平台侧操作人userid',
  `before_status` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '变更前状态值',
  `after_status` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '变更后状态值',
  `action_result` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '动作结果，如SUCCESS、FAIL、PASS、REJECT',
  `comment_text` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核意见或备注',
  `raw_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '原始请求、响应或回调报文JSON字符串，不使用json类型',
  `extra_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '扩展字段JSON字符串，不使用json类型',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_wf_approval_log_business_record_id`(`business_record_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_log_approval_instance_id`(`approval_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_log_approval_task_id`(`approval_task_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_log_action_type`(`action_type` ASC) USING BTREE,
  INDEX `idx_wf_approval_log_action_source`(`action_source` ASC) USING BTREE,
  INDEX `idx_wf_approval_log_operator_user_id`(`operator_user_id` ASC) USING BTREE,
  INDEX `idx_wf_approval_log_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 94 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审核动作日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for wf_approval_task
-- ----------------------------
DROP TABLE IF EXISTS `wf_approval_task`;
CREATE TABLE `wf_approval_task`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `business_record_id` bigint NOT NULL COMMENT '业务审核主记录ID',
  `approval_instance_id` bigint NOT NULL COMMENT '审核实例ID',
  `provider_type` tinyint NOT NULL COMMENT '审核提供方：1本地 2企业微信 3钉钉',
  `external_task_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部任务ID，如钉钉任务ID',
  `external_node_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '外部节点ID',
  `node_code` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点编码',
  `node_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点名称',
  `node_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '节点类型：START、APPROVAL、CC、END',
  `node_order` int NOT NULL DEFAULT 0 COMMENT '节点顺序',
  `approver_user_id` bigint NULL DEFAULT NULL COMMENT '本地审核人ID',
  `approver_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核人姓名',
  `approver_platform_user_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '平台侧审核人userid',
  `task_status` tinyint NOT NULL DEFAULT 1 COMMENT '任务状态：1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过',
  `action_result` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '动作结果：PASS、REJECT、TRANSFER、SKIP',
  `comment_text` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核意见',
  `assigned_at` datetime NULL DEFAULT NULL COMMENT '任务分配时间',
  `finished_at` datetime NULL DEFAULT NULL COMMENT '任务完成时间',
  `raw_payload_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '平台节点或任务原始数据JSON字符串，不使用json类型',
  `extra_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '扩展字段JSON字符串，不使用json类型',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_wf_task_business_record_id`(`business_record_id` ASC) USING BTREE,
  INDEX `idx_wf_task_approval_instance_id`(`approval_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_task_provider_type`(`provider_type` ASC) USING BTREE,
  INDEX `idx_wf_task_external_task_id`(`external_task_id` ASC) USING BTREE,
  INDEX `idx_wf_task_approver_user_id`(`approver_user_id` ASC) USING BTREE,
  INDEX `idx_wf_task_approver_platform_user_id`(`approver_platform_user_id` ASC) USING BTREE,
  INDEX `idx_wf_task_status`(`task_status` ASC) USING BTREE,
  INDEX `idx_wf_task_assigned_at`(`assigned_at` ASC) USING BTREE,
  INDEX `idx_wf_task_finished_at`(`finished_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 32 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审核任务表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for wf_business_record
-- ----------------------------
DROP TABLE IF EXISTS `wf_business_record`;
CREATE TABLE `wf_business_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `business_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型，如DOC_PUBLISH、DOC_VOID、DOC_VERSION_PUBLISH',
  `business_id` bigint NOT NULL COMMENT '业务对象ID，如文档ID、版本ID',
  `business_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务单号，可用于展示和检索',
  `business_title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务标题',
  `approval_enabled` tinyint NOT NULL DEFAULT 1 COMMENT '发起时是否启用审核：0否 1是',
  `approval_mode` tinyint NOT NULL COMMENT '审核模式：1本地审核 2外部审批平台 3免审直发',
  `provider_type` tinyint NOT NULL COMMENT '审核提供方：1本地 2企业微信 3钉钉',
  `provider_config_id` bigint NULL DEFAULT NULL COMMENT '平台配置ID，外部审批时使用',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '业务审核状态：1待发起 2审核中 3已通过 4已驳回 5已撤回 6已关闭 7异常',
  `current_instance_id` bigint NULL DEFAULT NULL COMMENT '当前审核实例ID',
  `latest_instance_id` bigint NULL DEFAULT NULL COMMENT '最近一次审核实例ID',
  `apply_reason` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起原因或申请说明',
  `form_data_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '业务表单快照JSON字符串，不使用json类型',
  `config_snapshot_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '发起时全局审核配置快照JSON字符串，不使用json类型',
  `result_summary` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核结果摘要',
  `approved_at` datetime NULL DEFAULT NULL COMMENT '审核通过时间',
  `rejected_at` datetime NULL DEFAULT NULL COMMENT '审核驳回时间',
  `recalled_at` datetime NULL DEFAULT NULL COMMENT '撤回时间',
  `closed_at` datetime NULL DEFAULT NULL COMMENT '关闭时间',
  `created_by` bigint NOT NULL COMMENT '发起人ID',
  `created_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '发起人姓名',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人姓名',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `active_business_id` bigint GENERATED ALWAYS AS ((case when (`status` in (1,2)) then `business_id` else NULL end)) STORED COMMENT '活动审核业务ID' NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_wf_business_record_active`(`business_type` ASC, `active_business_id` ASC) USING BTREE,
  INDEX `idx_wf_business_record_business`(`business_type` ASC, `business_id` ASC) USING BTREE,
  INDEX `idx_wf_business_record_business_no`(`business_no` ASC) USING BTREE,
  INDEX `idx_wf_business_record_status`(`status` ASC) USING BTREE,
  INDEX `idx_wf_business_record_provider_type`(`provider_type` ASC) USING BTREE,
  INDEX `idx_wf_business_record_provider_config_id`(`provider_config_id` ASC) USING BTREE,
  INDEX `idx_wf_business_record_current_instance_id`(`current_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_business_record_latest_instance_id`(`latest_instance_id` ASC) USING BTREE,
  INDEX `idx_wf_business_record_created_by`(`created_by` ASC) USING BTREE,
  INDEX `idx_wf_business_record_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 32 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '业务审核主记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for wf_provider_config
-- ----------------------------
DROP TABLE IF EXISTS `wf_provider_config`;
CREATE TABLE `wf_provider_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `provider_type` tinyint NOT NULL COMMENT '审核提供方：2企业微信 3钉钉',
  `provider_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '平台配置编码，如WECOM、DINGTALK',
  `provider_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '平台配置名称',
  `corp_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '企业ID，如企微corpId、钉钉corpId',
  `agent_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '应用ID，如企业微信agentId',
  `app_key` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '应用Key，如钉钉appKey',
  `app_secret` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '应用Secret，允许明文存储',
  `approval_template_id` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审批模板ID：企微template_id或钉钉processCode',
  `callback_token` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '回调Token，企业微信等场景使用',
  `callback_aes_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '回调EncodingAESKey，企业微信等场景使用',
  `callback_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '回调地址',
  `access_token` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '平台access_token缓存',
  `token_expires_at` datetime NULL DEFAULT NULL COMMENT 'token过期时间',
  `token_refresh_at` datetime NULL DEFAULT NULL COMMENT '最近一次刷新token时间',
  `token_refresh_status` tinyint NOT NULL DEFAULT 0 COMMENT 'token刷新状态：0未刷新 1成功 2失败',
  `token_error_message` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最近一次token刷新错误信息',
  `submit_config_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '发起审批扩展配置JSON字符串，不使用json类型',
  `callback_config_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '回调扩展配置JSON字符串，不使用json类型',
  `extra_config_text` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '其他扩展配置JSON字符串，不使用json类型',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用：0否 1是',
  `remark` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `created_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '创建人姓名',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '更新人ID',
  `updated_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '更新人姓名',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，用于无Redis场景下并发刷新token',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_wf_provider_config_code`(`provider_code` ASC) USING BTREE,
  UNIQUE INDEX `uk_wf_provider_config_provider_type`(`provider_type` ASC) USING BTREE,
  INDEX `idx_wf_provider_config_enabled`(`enabled` ASC) USING BTREE,
  INDEX `idx_wf_provider_config_token_expires_at`(`token_expires_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审核平台配置与token缓存表' ROW_FORMAT = DYNAMIC;

SET FOREIGN_KEY_CHECKS = 1;

-- 用户确认追加：智能检索派生索引与持久任务
-- MySQL 8.0；只在本地/部署目标库运行，可重复执行，不重置已启用的配置。
CREATE TABLE IF NOT EXISTS doc_search_chunk (
  id bigint NOT NULL AUTO_INCREMENT,
  document_id bigint NOT NULL,
  version_id bigint NOT NULL,
  chunk_no int NOT NULL,
  chunk_text text NOT NULL,
  content_hash char(64) NOT NULL,
  locator varchar(128) NOT NULL,
  fingerprint char(64) NOT NULL,
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(id), UNIQUE KEY uk_search_chunk_version(version_id,chunk_no),
  KEY idx_search_chunk_document(document_id),
  FULLTEXT KEY ft_search_text(chunk_text) WITH PARSER ngram,
  CONSTRAINT fk_search_chunk_document FOREIGN KEY(document_id) REFERENCES doc_document(id) ON DELETE CASCADE,
  CONSTRAINT fk_search_chunk_version FOREIGN KEY(version_id) REFERENCES doc_version(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 队列保留文档删除后的清理任务，因此不加文档外键。
CREATE TABLE IF NOT EXISTS doc_search_task (
  document_id bigint NOT NULL PRIMARY KEY,
  revision bigint NOT NULL DEFAULT 1,
  status varchar(16) NOT NULL DEFAULT 'PENDING',
  attempts int NOT NULL DEFAULT 0,
  available_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  locked_at datetime NULL,
  claim_token char(36) NULL,
  error_category varchar(40) NULL,
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_search_task_ready(status,available_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
