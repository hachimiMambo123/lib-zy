import type { PageResult } from '@/types/api'
import type {

  CategoryDetail,
  CategoryField,
  CategoryFieldPayload,
  CategoryNode,
  CategoryPayload,
  PermissionRule,
  PermissionRulePayload,
  PermissionRuleQuery,
  PermissionSubject,
  PermissionTarget,
  VersionRule,
  VersionRuleOption,
  VersionRulePayload,
  VersionRuleQuery,
} from '@/types/document-config'
import type {

  AccessLog,
  ChangeLog,
  DocumentAccess,
  DocumentDetail,
  DocumentExtValue,
  DocumentPayload,
  DocumentQuery,
  DocumentRow,
  DocumentVersion,
} from '@/types/document'
import type {
 Tag, TagPayload } from '@/types/document-config'
import type { ApprovalFlow, SubmitApprovalPayload } from '@/types/workflow'
import { del, get, post, put, type RequestOptions } from '@/api/request'

/**
 * 文档中心接口（模块四：分类与扩展字段）。
 *
 * 权限口径（与「分类管理」页的按钮同名同义）：
 *   doc:category:view 分类树与详情；doc:category:add / edit / delete 增删改；
 *   doc:category:fieldConfig 扩展字段；doc:category:bindVersionRule 分类权限规则。
 */

/* ------------------------------- 分类 ------------------------------- */

/**
 * 分类树（含停用分类）。
 *
 * `options` 里可以传 `silent`：台账左侧的「分类目录」面板是自动拉取的辅助数据，
 * 没有 `doc:category:view` 的账号取不到时面板留空即可，不必弹权限提示。
 */
export function getCategoryTree(options?: RequestOptions): Promise<CategoryNode[]> {
  return get<CategoryNode[]>('/doc/categories/tree', undefined, options)
}

/** 分类详情 */
export function getCategory(id: number): Promise<CategoryDetail> {
  return get<CategoryDetail>(`/doc/categories/${id}`)
}

/** 新增分类（给 parentId 即新增子类） */
export function createCategory(payload: CategoryPayload): Promise<number> {
  return post<number>('/doc/categories', payload)
}

/** 编辑分类（上级不可改） */
export function updateCategory(id: number, payload: CategoryPayload): Promise<void> {
  return put<void>(`/doc/categories/${id}`, payload)
}

/** 删除分类（无下级分类、无文档归属才允许） */
export function deleteCategory(id: number): Promise<void> {
  return del<void>(`/doc/categories/${id}`)
}

/* ---------------------------- 扩展字段 ---------------------------- */

/** 生效字段列表（本级 + 继承） */
export function listCategoryFields(categoryId: number): Promise<CategoryField[]> {
  return get<CategoryField[]>(`/doc/categories/${categoryId}/fields`)
}

/** 新增本级扩展字段 */
export function createCategoryField(categoryId: number, payload: CategoryFieldPayload): Promise<number> {
  return post<number>(`/doc/categories/${categoryId}/fields`, payload)
}

/** 编辑本级扩展字段（字段编码不可改） */
export function updateCategoryField(
  categoryId: number,
  fieldId: number,
  payload: CategoryFieldPayload,
): Promise<void> {
  return put<void>(`/doc/categories/${categoryId}/fields/${fieldId}`, payload)
}

/** 启用 / 停用本级扩展字段 */
export function updateCategoryFieldStatus(
  categoryId: number,
  fieldId: number,
  status: number,
): Promise<void> {
  return put<void>(`/doc/categories/${categoryId}/fields/${fieldId}/status`, { status })
}

/** 删除本级扩展字段（已录过值的字段会被拒绝） */
export function deleteCategoryField(categoryId: number, fieldId: number): Promise<void> {
  return del<void>(`/doc/categories/${categoryId}/fields/${fieldId}`)
}

/* ---------------------------- 分类权限 ---------------------------- */

/** 某分类的权限规则列表 */
export function listCategoryPermissions(categoryId: number): Promise<PermissionRule[]> {
  return get<PermissionRule[]>(`/doc/categories/${categoryId}/permissions`)
}

/** 添加一条分类权限规则 */
export function createCategoryPermission(
  categoryId: number,
  payload: PermissionRulePayload,
): Promise<number> {
  return post<number>(`/doc/categories/${categoryId}/permissions`, payload)
}

/** 删除一条分类权限规则 */
export function deleteCategoryPermission(categoryId: number, ruleId: number): Promise<void> {
  return del<void>(`/doc/categories/${categoryId}/permissions/${ruleId}`)
}

/** 权限主体候选项：1角色 2部门 3用户（用户按关键字模糊搜索） */
export function listPermissionSubjects(subjectType: number, keyword?: string): Promise<PermissionSubject[]> {
  return get<PermissionSubject[]>('/doc/permission-subjects', { subjectType, keyword })
}

/* ---------------------------- 版本规则 ---------------------------- */

/** 版本规则分页查询（规则名称 / 规则编码 / 规则类型 / 状态） */
export function pageVersionRules(query: VersionRuleQuery): Promise<PageResult<VersionRule>> {
  return get<PageResult<VersionRule>>('/doc/version-rules', { ...query })
}

/** 版本规则详情 */
export function getVersionRule(id: number): Promise<VersionRule> {
  return get<VersionRule>(`/doc/version-rules/${id}`)
}

/** 新增版本规则 */
export function createVersionRule(payload: VersionRulePayload): Promise<number> {
  return post<number>('/doc/version-rules', payload)
}

/** 编辑版本规则 */
export function updateVersionRule(id: number, payload: VersionRulePayload): Promise<void> {
  return put<void>(`/doc/version-rules/${id}`, payload)
}

/** 启用 / 停用版本规则 */
export function updateVersionRuleStatus(id: number, status: number): Promise<void> {
  return put<void>(`/doc/version-rules/${id}/status`, { status })
}

/** 删除版本规则（被分类或文档绑定时会被拒绝） */
export function deleteVersionRule(id: number): Promise<void> {
  return del<void>(`/doc/version-rules/${id}`)
}

/**
 * 版本规则下拉项（分类编辑、文档编辑抽屉里绑定默认规则用）。
 *
 * `silent` 用于文档详情页这类自动拉取辅助数据的地方（没有 `doc:versionRule:view` 时下拉留空）。
 */
export function listVersionRuleOptions(options?: RequestOptions): Promise<VersionRuleOption[]> {
  return get<VersionRuleOption[]>('/doc/version-rules/options', undefined, options)
}

/* ---------------------------- 权限规则（集中维护） ---------------------------- */

/** 权限规则分页查询（按目标类型与目标筛选）；`silent` 用于详情页自动拉取时静默降级 */
export function pagePermissionRules(
  query: PermissionRuleQuery,
  options?: RequestOptions,
): Promise<PageResult<PermissionRule>> {
  return get<PageResult<PermissionRule>>('/doc/permission-rules', { ...query }, options)
}

/** 目标候选项：1分类 2文档 */
export function listPermissionTargets(targetType: number, keyword?: string): Promise<PermissionTarget[]> {
  return get<PermissionTarget[]>('/doc/permission-rules/targets', { targetType, keyword })
}

/** 新增权限规则（目标由请求体给出） */
export function createPermissionRule(payload: PermissionRulePayload): Promise<number> {
  return post<number>('/doc/permission-rules', payload)
}

/** 编辑权限规则（目标、主体与动作都可改） */
export function updatePermissionRule(id: number, payload: PermissionRulePayload): Promise<void> {
  return put<void>(`/doc/permission-rules/${id}`, payload)
}

/** 删除权限规则 */
export function deletePermissionRule(id: number): Promise<void> {
  return del<void>(`/doc/permission-rules/${id}`)
}

/* ---------------------------- 文档台账与详情（模块五） ---------------------------- */

/** 台账分页查询（编号、名称、图号、负责人、部门、状态、分类与扩展字段组合筛选） */
export function pageDocuments(query: DocumentQuery): Promise<PageResult<DocumentRow>> {
  return post<PageResult<DocumentRow>>('/doc/documents/query', query)
}

/**
 * 台账「负责人」下拉候选项（筛选区与新增/编辑抽屉共用）。
 *
 * 文档模块自己的接口，不依赖 `system:user:view`——普通用户只有台账权限时，
 * 复用用户管理的分页接口会被 403，下拉变空（待办清单第 75 条）。
 */
export function getOwnerOptions(keyword?: string): Promise<PermissionSubject[]> {
  return get<PermissionSubject[]>('/doc/documents/owner-options', {
    keyword: keyword && keyword.trim() ? keyword.trim() : undefined,
  })
}

/** 文档详情（摘要 + 概览） */
export function getDocument(id: number): Promise<DocumentDetail> {
  return get<DocumentDetail>(`/doc/documents/${id}`)
}

/** 当前用户对该文档可用的动作（按钮显隐用） */
export function getDocumentAccess(id: number): Promise<DocumentAccess> {
  return get<DocumentAccess>(`/doc/documents/${id}/access`)
}

/** 新增文档 */
export function createDocument(payload: DocumentPayload): Promise<number> {
  return post<number>('/doc/documents', payload)
}

/** 编辑文档（编号不可改） */
export function updateDocument(id: number, payload: DocumentPayload): Promise<void> {
  return put<void>(`/doc/documents/${id}`, payload)
}

/** 作废文档 */
export function voidDocument(id: number, reason?: string): Promise<void> {
  return put<void>(`/doc/documents/${id}/void`, { reason })
}

/** 归档文档 */
export function archiveDocument(id: number, reason?: string): Promise<void> {
  return put<void>(`/doc/documents/${id}/archive`, { reason })
}

/** 重新启用已作废 / 已归档的文档 */
export function enableDocument(id: number): Promise<void> {
  return put<void>(`/doc/documents/${id}/enable`)
}

/** 删除文档（只有草稿能删） */
export function deleteDocument(id: number): Promise<void> {
  return del<void>(`/doc/documents/${id}`)
}

/** 设置文档级版本规则 */
export function setDocumentVersionRule(id: number, versionRuleId: number | null): Promise<void> {
  return put<void>(`/doc/documents/${id}/version-rule`, { versionRuleId })
}

/** 绑定 / 解绑标签（整表覆盖） */
export function bindDocumentTags(id: number, tagIds: number[]): Promise<void> {
  return put<void>(`/doc/documents/${id}/tags`, { tagIds })
}

/** 版本列表（当前版本排最前） */
export function listDocumentVersions(id: number): Promise<DocumentVersion[]> {
  return get<DocumentVersion[]>(`/doc/documents/${id}/versions`)
}

/** 上传新版本：文件先经通用上传拿到 fileId，再登记版本 */
export function uploadDocumentVersion(
  id: number,
  payload: { fileId: number; versionNo?: string; bumpMajor?: boolean; changeSummary?: string },
): Promise<number> {
  return post<number>(`/doc/documents/${id}/versions`, payload)
}

/** 发布版本 */
export function publishDocumentVersion(id: number, versionId: number): Promise<void> {
  return put<void>(`/doc/documents/${id}/versions/${versionId}/publish`)
}

/** 版本回滚（把历史版本内容作为新版本产生） */
export function rollbackDocumentVersion(
  id: number,
  versionId: number,
  changeSummary?: string,
): Promise<number> {
  return post<number>(`/doc/documents/${id}/versions/${versionId}/rollback`, { changeSummary })
}

/** 重试上传：给上传失败的版本重新绑定文件 */
export function retryDocumentVersionFile(id: number, versionId: number, fileId: number): Promise<void> {
  return put<void>(`/doc/documents/${id}/versions/${versionId}/file`, { fileId })
}

/**
 * 提交审核（模块七）：把草稿 / 已驳回的版本送审，返回业务审核主记录ID。
 *
 * 权限标识 `doc:document:submitApproval`；文档级还要有"上传版本"动作
 * （权限规则里这个开关的说明就是"上传、提交审批和回滚版本"）。
 */
export function submitDocumentApproval(
  id: number,
  versionId: number,
  payload: SubmitApprovalPayload = {},
): Promise<number> {
  return post<number>(`/doc/documents/${id}/versions/${versionId}/submit-approval`, payload)
}

/**
 * 文档详情「审批流程」页签：版本筛选 + 审批状态 / 流程名称 / 当前节点 + 节点表。
 *
 * 该接口要 `doc:document:viewHistory`；详情页把它当辅助数据自动拉取，取不到时页签显示空态，
 * 因此这里支持 `silent`（不要为它弹一条权限提示）。
 */
export function getDocumentApprovalFlow(
  id: number,
  versionId?: number | null,
  options?: RequestOptions,
): Promise<ApprovalFlow> {
  return get<ApprovalFlow>(
    `/doc/documents/${id}/approval-flow`,
    versionId ? { versionId } : undefined,
    options,
  )
}

/** 文档的扩展字段与值 */
export function listDocumentExtFields(id: number): Promise<DocumentExtValue[]> {
  return get<DocumentExtValue[]>(`/doc/documents/${id}/ext-fields`)
}

/** 保存扩展字段值（字段ID → 值；值为空表示清空） */
export function saveDocumentExtFields(id: number, values: Record<string, string>): Promise<void> {
  return put<void>(`/doc/documents/${id}/ext-fields`, values)
}

/** 文档变更日志 */
export function listDocumentChangeLogs(id: number, limit = 50): Promise<ChangeLog[]> {
  return get<ChangeLog[]>(`/doc/documents/${id}/logs/change`, { limit })
}

/** 文档访问日志 */
export function listDocumentAccessLogs(id: number, limit = 50): Promise<AccessLog[]> {
  return get<AccessLog[]>(`/doc/documents/${id}/logs/access`, { limit })
}

/* ------------------------------- 标签管理 ------------------------------- */

/**
 * 标签列表（带使用量）。
 *
 * 标签管理页与编辑抽屉里由用户主动打开，保持默认的失败提示；
 * 文档详情页的「标签」页签是自动拉取的辅助数据，那里传 `silent`。
 */
export function listTags(options?: RequestOptions): Promise<Tag[]> {
  return get<Tag[]>('/doc/tags', undefined, options)
}

/** 新增标签 */
export function createTag(payload: TagPayload): Promise<number> {
  return post<number>('/doc/tags', payload)
}

/** 编辑标签 */
export function updateTag(id: number, payload: TagPayload): Promise<void> {
  return put<void>(`/doc/tags/${id}`, payload)
}

/** 删除标签（还有文档在用会被拒绝） */
export function deleteTag(id: number): Promise<void> {
  return del<void>(`/doc/tags/${id}`)
}
