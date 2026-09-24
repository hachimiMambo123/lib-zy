/**
 * 文档中心的码值与选项文案，取值与 doc_category_field.field_type、
 * doc_permission_rule.subject_type 一致（AGENTS.md 第 6 节），不要在页面里裸写数字。
 */

/** doc_category_field.field_type：1文本 2数字 3日期 4下拉 5布尔 */
export const FieldType = {
  TEXT: 1,
  NUMBER: 2,
  DATE: 3,
  SELECT: 4,
  BOOLEAN: 5,
} as const

/** 字段类型下拉与列表文案，顺序与需求 M04-007 一致 */
export const FIELD_TYPE_OPTIONS = [
  { value: FieldType.TEXT, label: '文本' },
  { value: FieldType.NUMBER, label: '数字' },
  { value: FieldType.DATE, label: '日期' },
  { value: FieldType.SELECT, label: '下拉' },
  { value: FieldType.BOOLEAN, label: '布尔' },
] as const

export function fieldTypeLabel(fieldType: number | null | undefined): string {
  return FIELD_TYPE_OPTIONS.find((item) => item.value === fieldType)?.label ?? '-'
}

/** doc_permission_rule.subject_type：1角色 2部门 3用户 */
export const PermissionSubjectType = {
  ROLE: 1,
  DEPT: 2,
  USER: 3,
} as const

/** 主体类型下拉，默认与线上一致为「部门」 */
export const SUBJECT_TYPE_OPTIONS = [
  { value: PermissionSubjectType.ROLE, label: '角色' },
  { value: PermissionSubjectType.DEPT, label: '部门' },
  { value: PermissionSubjectType.USER, label: '用户' },
] as const

export function subjectTypeLabel(subjectType: number | null | undefined): string {
  return SUBJECT_TYPE_OPTIONS.find((item) => item.value === subjectType)?.label ?? '-'
}

/**
 * 权限动作：字段名、列名与说明文案都取自线上「新增权限规则」弹窗里的七个开关。
 * 默认值也与线上一致：只有「查看」默认打开。
 */
export const PERMISSION_ACTIONS = [
  { key: 'canView', label: '查看', description: '打开详情、预览和基础信息。', defaultValue: 1 },
  { key: 'canDownload', label: '下载', description: '下载当前版本、历史版本或预览文件。', defaultValue: 0 },
  { key: 'canUploadVersion', label: '上传版本', description: '上传、提交审批和回滚版本。', defaultValue: 0 },
  { key: 'canEditMeta', label: '编辑元数据', description: '编辑文档信息、标签和扩展字段。', defaultValue: 0 },
  { key: 'canPublish', label: '发布', description: '发布已审批版本。', defaultValue: 0 },
  { key: 'canApprove', label: '可审核', description: '审核文档版本的通过或驳回。', defaultValue: 0 },
  { key: 'canVoid', label: '作废/归档', description: '作废文档、作废版本或归档文档。', defaultValue: 0 },
] as const

/** 是 / 否文案（列表里的开关列统一用它） */
export function yesNoLabel(value: number | null | undefined): string {
  return value === 1 ? '是' : '否'
}

/** 允许 / 禁止文案：版本规则列表里的三个开关按线上口径显示「允许 / 禁止」 */
export function allowLabel(value: number | null | undefined): string {
  return value === 1 ? '允许' : '禁止'
}

/** doc_version_rule.rule_type：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留 */
export const VersionRuleType = {
  ALPHA: 1,
  MAJOR: 2,
  MAJOR_MINOR: 3,
  DATE_SEQ: 4,
  MANUAL: 5,
  CUSTOM: 6,
} as const

/** 规则类型下拉与列表文案，顺序与线上一致 */
export const VERSION_RULE_TYPE_OPTIONS = [
  { value: VersionRuleType.ALPHA, label: '字母递增' },
  { value: VersionRuleType.MAJOR, label: '主版本递增' },
  { value: VersionRuleType.MAJOR_MINOR, label: '主次版本递增' },
  { value: VersionRuleType.DATE_SEQ, label: '日期+流水' },
  { value: VersionRuleType.MANUAL, label: '手工输入正则校验' },
  { value: VersionRuleType.CUSTOM, label: '自定义扩展预留' },
] as const

export function versionRuleTypeLabel(ruleType: number | null | undefined): string {
  return VERSION_RULE_TYPE_OPTIONS.find((item) => item.value === ruleType)?.label ?? '-'
}

/** doc_permission_rule.target_type：1分类 2文档 */
export const PermissionTargetType = {
  CATEGORY: 1,
  DOCUMENT: 2,
} as const

/** 目标类型下拉（权限规则页的筛选与新增都用它） */
export const TARGET_TYPE_OPTIONS = [
  { value: PermissionTargetType.CATEGORY, label: '分类' },
  { value: PermissionTargetType.DOCUMENT, label: '文档' },
] as const

export function targetTypeLabel(targetType: number | null | undefined): string {
  return TARGET_TYPE_OPTIONS.find((item) => item.value === targetType)?.label ?? '-'
}

/** doc_document.status：1草稿 2待审核 3已发布 4已作废 5已归档 */
export const DocStatus = {
  DRAFT: 1,
  PENDING_APPROVAL: 2,
  PUBLISHED: 3,
  VOIDED: 4,
  ARCHIVED: 5,
} as const

export const DOC_STATUS_OPTIONS = [
  { value: DocStatus.DRAFT, label: '草稿' },
  { value: DocStatus.PENDING_APPROVAL, label: '待审核' },
  { value: DocStatus.PUBLISHED, label: '已发布' },
  { value: DocStatus.VOIDED, label: '已作废' },
  { value: DocStatus.ARCHIVED, label: '已归档' },
] as const

export function docStatusLabel(status: number | null | undefined): string {
  return DOC_STATUS_OPTIONS.find((item) => item.value === status)?.label ?? '-'
}

/** doc_document.access_policy：1公开 2继承分类 3自定义 */
export const AccessPolicy = {
  PUBLIC: 1,
  INHERIT_CATEGORY: 2,
  CUSTOM: 3,
} as const

export const ACCESS_POLICY_OPTIONS = [
  { value: AccessPolicy.PUBLIC, label: '公开' },
  { value: AccessPolicy.INHERIT_CATEGORY, label: '继承分类' },
  { value: AccessPolicy.CUSTOM, label: '自定义' },
] as const

export function accessPolicyLabel(policy: number | null | undefined): string {
  return ACCESS_POLICY_OPTIONS.find((item) => item.value === policy)?.label ?? '-'
}

/** doc_document.confidentiality_level：1普通 2内部 3受限 4机密 */
export const CONFIDENTIALITY_OPTIONS = [
  { value: 1, label: '普通' },
  { value: 2, label: '内部' },
  { value: 3, label: '受限' },
  { value: 4, label: '机密' },
] as const

export function confidentialityLabel(level: number | null | undefined): string {
  return CONFIDENTIALITY_OPTIONS.find((item) => item.value === level)?.label ?? '-'
}

/** doc_document.control_level：1非受控 2受控 */
export const CONTROL_LEVEL_OPTIONS = [
  { value: 1, label: '非受控' },
  { value: 2, label: '受控' },
] as const

export function controlLevelLabel(level: number | null | undefined): string {
  return CONTROL_LEVEL_OPTIONS.find((item) => item.value === level)?.label ?? '-'
}

/** doc_document.source_type：1内部文件 2外来文件 */
export const SOURCE_TYPE_OPTIONS = [
  { value: 1, label: '内部文件' },
  { value: 2, label: '外来文件' },
] as const

export function sourceTypeLabel(type: number | null | undefined): string {
  return SOURCE_TYPE_OPTIONS.find((item) => item.value === type)?.label ?? '-'
}

/** doc_version.version_type：1初版 2修订版 3回滚生成版 */
export const DOC_VERSION_TYPE_OPTIONS = [
  { value: 1, label: '初版' },
  { value: 2, label: '修订版' },
  { value: 3, label: '回滚生成版' },
] as const

export function docVersionTypeLabel(type: number | null | undefined): string {
  return DOC_VERSION_TYPE_OPTIONS.find((item) => item.value === type)?.label ?? '-'
}

/** doc_version.status：1草稿 2待审核 3已发布 4已驳回 5已作废 */
export const DOC_VERSION_STATUS_OPTIONS = [
  { value: 1, label: '草稿' },
  { value: 2, label: '待审核' },
  { value: 3, label: '已发布' },
  { value: 4, label: '已驳回' },
  { value: 5, label: '已作废' },
] as const

export function docVersionStatusLabel(status: number | null | undefined): string {
  return DOC_VERSION_STATUS_OPTIONS.find((item) => item.value === status)?.label ?? '-'
}

/** doc_version.file_upload_status：0待上传 1上传中 2上传成功 3上传失败 */
export function fileUploadStatusLabel(status: number | null | undefined): string {
  if (status === 0) return '待上传'
  if (status === 1) return '上传中'
  if (status === 2) return '上传成功'
  if (status === 3) return '上传失败'
  return '-'
}

/** doc_access_log.access_type：1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本 */
export function docAccessTypeLabel(type: number | null | undefined): string {
  if (type === 1) return '查看详情'
  if (type === 2) return '在线预览'
  if (type === 3) return '下载原件'
  if (type === 4) return '下载受控件'
  if (type === 5) return '查看历史版本'
  return '-'
}

/** doc_change_log.change_type 的中文说明（取值来自字典，展示时翻译） */
export function changeTypeLabel(changeType: string | null | undefined): string {
  const map: Record<string, string> = {
    CREATE_DOC: '新建文档',
    UPDATE_META: '更新元数据',
    UPLOAD_VERSION: '上传版本',
    PUBLISH: '发布版本',
    VOID: '作废 / 归档',
    ROLLBACK: '版本回滚',
    SUBMIT_APPROVAL: '提交审核',
    APPROVE: '审批通过',
    REJECT: '审批驳回',
  }
  return changeType ? map[changeType] ?? changeType : '-'
}
