/**
 * 文档中心（模块四：分类与扩展字段）的类型定义，与后端 VO / DTO 一一对应。
 */

/** 分类树节点 */
export interface CategoryNode {
  id: number
  parentId: number
  categoryName: string
  categoryCode: string
  /** 1启用 0停用 */
  status: number
  children?: CategoryNode[] | null
}

/** 分类详情（右侧基础信息区） */
export interface CategoryDetail {
  id: number
  parentId: number
  parentName: string
  categoryName: string
  categoryCode: string
  versionRuleId: number | null
  versionRuleName: string | null
  status: number
  sortNo: number
}

/** 新增 / 编辑分类的请求体 */
export interface CategoryPayload {
  parentId?: number | null
  categoryName: string
  categoryCode: string
  versionRuleId?: number | null
  sortNo?: number | null
  status?: number | null
}

/** 分类扩展字段（本级与继承共用一个列表） */
export interface CategoryField {
  id: number
  ownerCategoryId: number
  ownerCategoryName: string
  /** true 继承而来（只读），false 本级可维护 */
  inherited: boolean
  fieldCode: string
  fieldName: string
  /** 1文本 2数字 3日期 4下拉 5布尔 */
  fieldType: number
  /** 1是 0否 */
  isRequired: number
  /** 1是 0否 */
  isSearchable: number
  sortNo: number
  /** 下拉选项（field_type = 4） */
  options: string[]
  /** 1启用 0停用 */
  status: number
}

/** 新增 / 编辑扩展字段的请求体（编辑时 fieldCode 不参与） */
export interface CategoryFieldPayload {
  fieldName: string
  fieldCode?: string
  fieldType: number
  isRequired?: number
  isSearchable?: number
  sortNo?: number
  options?: string[]
  status?: number
}

/** 权限规则 */
export interface PermissionRule {
  id: number
  /** 1分类 2文档 */
  targetType: number
  targetId: number
  targetName: string | null
  targetCode: string | null
  subjectType: number
  subjectId: number
  subjectName: string | null
  subjectCode: string | null
  canView: number
  canDownload: number
  canUploadVersion: number
  canEditMeta: number
  canPublish: number
  canApprove: number
  canVoid: number
  createdAt: string | null
}

/** 新增 / 编辑权限规则的请求体（集中维护页会带上目标；分类管理页只提交主体与动作） */
export interface PermissionRulePayload {
  targetType?: number
  targetId?: number
  subjectType: number
  subjectId: number
  canView?: number
  canDownload?: number
  canUploadVersion?: number
  canEditMeta?: number
  canPublish?: number
  canApprove?: number
  canVoid?: number
}

/** 权限规则列表查询 */
export interface PermissionRuleQuery {
  pageNum: number
  pageSize: number
  targetType?: number | null
  targetId?: number | null
}

/** 权限规则的主体候选项 */
export interface PermissionSubject {
  id: number
  name: string
  code: string | null
}

/** 文档标签（标签管理页与文档详情共用） */
export interface Tag {
  id: number
  tagName: string
  color: string | null
  remark?: string | null
  documentCount?: number | null
  createdAt?: string | null
}

/** 新增 / 编辑标签的请求体 */
export interface TagPayload {
  tagName: string
  color?: string | null
}

/** 版本规则下拉项 */
export interface VersionRuleOption {
  id: number
  ruleName: string
  ruleCode: string
  ruleType: number
}

/** 版本规则（列表行与详情同一个结构） */
export interface VersionRule {
  id: number
  ruleName: string
  ruleCode: string
  /** 1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留 */
  ruleType: number
  formatPattern: string | null
  regexPattern: string | null
  initialVersion: string | null
  seqLength: number
  datePattern: string | null
  allowManualInput: number
  allowMajorIncrement: number
  allowMinorIncrement: number
  sortNo: number
  status: number
  description: string | null
  remark: string | null
  createdAt: string | null
  updatedAt: string | null
}

/** 新增 / 编辑版本规则的请求体 */
export interface VersionRulePayload {
  ruleName: string
  ruleCode: string
  ruleType: number
  formatPattern?: string | null
  regexPattern?: string | null
  initialVersion?: string | null
  seqLength?: number | null
  datePattern?: string | null
  allowManualInput?: number | null
  allowMajorIncrement?: number | null
  allowMinorIncrement?: number | null
  sortNo?: number | null
  status?: number | null
  description?: string | null
  remark?: string | null
}

/** 版本规则列表查询 */
export interface VersionRuleQuery {
  pageNum: number
  pageSize: number
  ruleName?: string
  ruleCode?: string
  ruleType?: number | null
  status?: number | null
}

/** 权限规则的目标候选项（分类或文档） */
export interface PermissionTarget {
  id: number
  name: string
  code: string | null
}
