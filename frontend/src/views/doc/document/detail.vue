<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'

import {
  archiveDocument,
  bindDocumentTags,
  createPermissionRule,
  deletePermissionRule,
  enableDocument,
  getDocument,
  getCategoryTree,
  getDocumentAccess,
  getDocumentApprovalFlow,
  listDocumentAccessLogs,
  listDocumentChangeLogs,
  listDocumentExtFields,
  listDocumentVersions,
  listPermissionSubjects,
  listTags,
  listVersionRuleOptions,
  pagePermissionRules,
  publishDocumentVersion,
  rollbackDocumentVersion,
  updateDocument,
  saveDocumentExtFields,
  submitDocumentApproval,
  uploadDocumentVersion,
  voidDocument,
} from '@/api/document'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import FileUpload from '@/components/FileUpload.vue'
import ContentRecognitionDialog from '@/components/ContentRecognitionDialog.vue'
import { recognizeFileContent } from '@/api/file'
import PermissionActionList from '@/components/PermissionActionList.vue'
import {
  FieldType,
  PERMISSION_ACTIONS,
  PermissionSubjectType,
  SUBJECT_TYPE_OPTIONS,
  accessPolicyLabel,
  changeTypeLabel,
  confidentialityLabel,
  controlLevelLabel,
  docAccessTypeLabel,
  docStatusLabel,
  docVersionStatusLabel,
  docVersionTypeLabel,
  fileUploadStatusLabel,
  sourceTypeLabel,
  subjectTypeLabel,
  yesNoLabel,
} from '@/constants/document'
import type {
  CategoryNode,
  PermissionRule,
  PermissionRulePayload,
  PermissionSubject,
  Tag,
  VersionRuleOption,
} from '@/types/document-config'
import type {

  AccessLog,
  ChangeLog,
  DocumentAccess,
  DocumentDetail,
  DocumentExtValue,
  DocumentVersion,
} from '@/types/document'
import type { ApprovalFlow } from '@/types/workflow'
import type { ContentRecognition } from '@/types/file'
import { useTabsStore } from '@/stores/tabs'
import {
  approvalActionTypeLabel,
  approvalInstanceStatusLabel,
} from '@/constants/workflow'

/**
 * 文档详情（需求 M05-003、M05-008 ~ M05-014）。
 *
 * 页面结构：
 *   - 标题「文档详情（名称）」+ 返回；摘要区右侧是 编辑数据 / 归档 / 作废；
 *   - 摘要：分类、图号、所属部门、负责人、父级文档、直接子级、访问策略、密级、管控级别；
 *   - 当前版本：版本号 + 文件名 + 上传新版本 / 预览当前版本 / 下载当前版本；
 *   - 页签：概览、版本、权限、扩展字段、标签、审批流程、审计日志（访问日志 / 变更日志）。
 *
 * 审批相关的两处入口由模块七提供（与本页的其他功能同一形态）：
 *   - **版本行上的「提交审核」**：把草稿 / 已驳回的版本送审，该按钮就在版本行的操作里；
 *   - **审批流程页签**：版本筛选 + 审批状态 / 流程名称 / 当前节点 + 流转节点表。
 * 预览与下载走模块九的文件服务。
 */
defineOptions({ name: 'DocDocumentDetail' })

const route = useRoute()
const router = useRouter()
const tabsStore = useTabsStore()
const documentId = computed(() => Number(route.params.id))

const loading = ref(false)
const detail = ref<DocumentDetail | null>(null)
const access = ref<DocumentAccess | null>(null)
const isReadOnlyDocument = computed(() => detail.value?.status === 4 || detail.value?.status === 5)
const activeTab = ref(route.query.tab === 'approval' ? 'approval' : 'overview')

const versions = ref<DocumentVersion[]>([])
const extFields = ref<DocumentExtValue[]>([])
const extForm = reactive<Record<string, string>>({})
const extSaving = ref(false)
const tags = ref<Tag[]>([])
const boundTagIds = ref<number[]>([])
const rules = ref<PermissionRule[]>([])
const changeLogs = ref<ChangeLog[]>([])
const accessLogs = ref<AccessLog[]>([])
const activeLogTab = ref('access')

const versionRuleOptions = ref<VersionRuleOption[]>([])
const uploadDialogVisible = ref(false)
const uploadedFileId = ref<number | null>(null)
const uploadedFileName = ref('')
const uploadForm = reactive({ versionNo: '', bumpMajor: false, changeSummary: '' })
const uploading = ref(false)
const recognitionVisible = ref(false)
const recognitionResult = ref<ContentRecognition | null>(null)
const recognitionCategories = ref<Array<{ id: number; label: string }>>([])

const previewVisible = ref(false)
const previewFileId = ref<number | null>(null)
const previewFileName = ref('')

const permissionDialogVisible = ref(false)
const permissionSubmitting = ref(false)
const subjectOptions = ref<PermissionSubject[]>([])
const permissionForm = reactive({
  subjectType: PermissionSubjectType.DEPT as number,
  subjectId: null as number | null,
  actions: PERMISSION_ACTIONS.map((action) => action.defaultValue) as number[],
})

/** 审批流程页签（模块七）：版本筛选 + 摘要 + 流转节点表；取不到数据时为 null，页签显示空态 */
const approvalFlow = ref<ApprovalFlow | null>(null)
function notificationVersionId(): number | null {
  const value = Number(route.query.versionId)
  return Number.isSafeInteger(value) && value > 0 ? value : null
}
const approvalVersionId = ref<number | null>(notificationVersionId())

/** 提交审核弹窗（版本行上的按钮） */
const submitApprovalVisible = ref(false)
const submitApprovalSubmitting = ref(false)
const submitApprovalForm = reactive({ versionId: 0, versionNo: '', applyReason: '' })

/**
 * 「当前版本」区在"还没有已发布版本"时退回展示的那条版本记录：最新的一条（按版本序号）。
 *
 * 用途：`detail.latestVersionNo` 由后端**在发布时**写入，传完初始版本还没发布时它是空，
 * 于是刚传完版本、版本页签里明明列着一条草稿版，顶部却写「还没有版本」、按钮还叫「上传初始版本」。
 * 已发布过的文档仍走 `latestVersionNo` 那条分支，口径不变。
 */
const latestVersion = computed<DocumentVersion | null>(() => {
  if (!versions.value.length) {
    return null
  }
  return versions.value.reduce((latest, item) => (item.versionSeq > latest.versionSeq ? item : latest))
})

onMounted(loadAll)
watch(documentId, () => {
  approvalVersionId.value = notificationVersionId()
  void loadAll()
})
watch(() => [route.query.tab, route.query.versionId], () => {
  if (route.path !== `/doc/document-detail/${detail.value?.id}` || route.query.tab !== 'approval') return
  activeTab.value = 'approval'
  approvalVersionId.value = notificationVersionId()
  void loadApprovalFlow()
})

/**
 * 顶部标签的标题带上文档名。
 *
 * 标签是布局层的 TabsBar 按路由 meta.title 先登记的（那时还没取到文档），这里拿到文档名后再改；
 * 同一个视图会被打开成多个标签（不同文档），只叫「文档详情」分不清是哪一个。
 */
watch(
  () => detail.value?.docName,
  (docName) => {
    if (docName) {
      tabsStore.setTitle(route.path, `文档详情（${docName}）`)
    }
  },
)

async function loadAll(): Promise<void> {
  if (!documentId.value) {
    return
  }
  loading.value = true
  try {
    detail.value = await getDocument(documentId.value)
    access.value = await getDocumentAccess(documentId.value)
    await Promise.all([
      loadVersions(),
      loadExtFields(),
      loadTags(),
      loadRules(),
      loadLogs(),
      loadVersionRuleOptions(),
      loadApprovalFlow(),
    ])
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

async function loadVersions(): Promise<void> {
  versions.value = await listDocumentVersions(documentId.value).catch(() => [])
}

async function loadExtFields(): Promise<void> {
  try {
    extFields.value = await listDocumentExtFields(documentId.value)
    Object.keys(extForm).forEach((key) => delete extForm[key])
    extFields.value.forEach((field) => {
      extForm[String(field.fieldId)] = field.value ?? ''
    })
  } catch {
    extFields.value = []
  }
}

/**
 * 标签页签的候选项：没有 `doc:tag:view` 时列表留空、绑定控件照常显示，不弹权限提示
 * （这是页面自动拉取的辅助数据，提示只会让人以为整页坏了）。
 */
async function loadTags(): Promise<void> {
  tags.value = await listTags({ silent: true }).catch(() => [])
  boundTagIds.value = (detail.value?.tags ?? []).map((tag) => tag.id)
}

/** 权限页签的规则表：同上，没有 `doc:permission:view` 时静默显示空表 */
async function loadRules(): Promise<void> {
  try {
    const result = await pagePermissionRules(
      { pageNum: 1, pageSize: 100, targetType: 2, targetId: documentId.value },
      { silent: true },
    )
    rules.value = result.records
  } catch {
    rules.value = []
  }
}

async function loadLogs(): Promise<void> {
  changeLogs.value = await listDocumentChangeLogs(documentId.value).catch(() => [])
  accessLogs.value = await listDocumentAccessLogs(documentId.value).catch(() => [])
}

/** 编辑抽屉里的版本规则下拉：同上，没有 `doc:versionRule:view` 时留空 */
async function loadVersionRuleOptions(): Promise<void> {
  versionRuleOptions.value = await listVersionRuleOptions({ silent: true }).catch(() => [])
}

/** 审批流程页签：指定版本时看那个版本，未指定时服务端给出当前版本 */
async function loadApprovalFlow(): Promise<void> {
  try {
    const flow = await getDocumentApprovalFlow(documentId.value, approvalVersionId.value, { silent: true })
    approvalFlow.value = flow
    approvalVersionId.value = flow.versionId
  } catch {
    // 没有「查看审批流程」权限或接口失败：页签显示空态，不影响页面其它部分
    approvalFlow.value = null
  }
}

/* ------------------------------ 提交审核（模块七） ------------------------------ */

function openSubmitApproval(version: DocumentVersion): void {
  submitApprovalForm.versionId = version.id
  submitApprovalForm.versionNo = version.versionNo
  submitApprovalForm.applyReason = ''
  submitApprovalVisible.value = true
}

async function handleSubmitApproval(): Promise<void> {
  submitApprovalSubmitting.value = true
  try {
    await submitDocumentApproval(documentId.value, submitApprovalForm.versionId, {
      applyReason: submitApprovalForm.applyReason.trim() || undefined,
    })
    ElMessage.success('已提交审核')
    submitApprovalVisible.value = false
    await loadAll()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitApprovalSubmitting.value = false
  }
}

/* ---------------------------- 归档 / 作废 / 启用 ---------------------------- */

async function handleArchive(): Promise<void> {
  const confirmed = await ElMessageBox.confirm('确定归档该文档？', '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  await archiveDocument(documentId.value)
  ElMessage.success('归档成功')
  await loadAll()
}

async function handleVoid(): Promise<void> {
  const confirmed = await ElMessageBox.confirm('确定作废该文档？', '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  await voidDocument(documentId.value)
  ElMessage.success('作废成功')
  await loadAll()
}

async function handleEnable(): Promise<void> {
  await enableDocument(documentId.value)
  ElMessage.success('启用成功')
  await loadAll()
}

function handleEdit(): void {
  void router.push({ path: '/doc/documents', query: { edit: String(documentId.value) } })
}

/* ------------------------------- 版本 ------------------------------- */

function openUploadVersion(): void {
  uploadForm.versionNo = ''
  uploadForm.bumpMajor = false
  uploadForm.changeSummary = ''
  uploadedFileId.value = null
  uploadedFileName.value = ''
  uploadDialogVisible.value = true
}

async function handleFileUploaded(file: { id: number; originalFileName: string }): Promise<void> {
  uploadedFileId.value = file.id
  uploadedFileName.value = file.originalFileName
  try {
    recognitionResult.value = await recognizeFileContent(file.id)
  } catch {
    recognitionResult.value = { fileId: file.id, docName: file.originalFileName.replace(/\.[^.]+$/, ''), docNo: null,
      effectiveDate: null, suggestedCategoryId: null, suggestedCategoryName: null,
      message: '文件已上传，请手动核对并填写文档信息。' }
  }
  try {
    const tree = await getCategoryTree({ silent: true })
    const flatten = (nodes: CategoryNode[]): void => {
      for (const node of nodes) {
        recognitionCategories.value.push({ id: node.id, label: node.categoryName })
        flatten(node.children ?? [])
      }
    }
    recognitionCategories.value = []
    flatten(tree)
  } catch {
    recognitionCategories.value = []
  }
  recognitionVisible.value = true
}

async function applyRecognition(value: ContentRecognition): Promise<void> {
  if (!detail.value) return
  try {
    await updateDocument(documentId.value, {
      docNo: detail.value.docNo,
      docName: value.docName || detail.value.docName,
      drawingNo: detail.value.drawingNo,
      categoryId: value.suggestedCategoryId ?? detail.value.categoryId,
      deptId: detail.value.deptId,
      ownerUserId: detail.value.ownerUserId,
      versionRuleId: detail.value.versionRuleId,
      tagIds: (detail.value.tags ?? []).map((tag) => tag.id),
      parentDocumentId: detail.value.parentDocumentId,
      accessPolicy: detail.value.accessPolicy,
      confidentialityLevel: detail.value.confidentialityLevel,
      controlLevel: detail.value.controlLevel,
      sourceType: detail.value.sourceType,
      keywords: detail.value.keywords,
      description: detail.value.description,
      effectiveDate: value.effectiveDate ? `${value.effectiveDate}T00:00:00` : detail.value.effectiveDate,
    })
    recognitionVisible.value = false
    ElMessage.success('识别建议已保存')
    await loadAll()
  } catch { /* request interceptor shows the reason */ }
}

async function submitVersion(): Promise<void> {
  if (uploadedFileId.value === null) {
    ElMessage.error('请先上传文件')
    return
  }
  uploading.value = true
  try {
    await uploadDocumentVersion(documentId.value, {
      fileId: uploadedFileId.value,
      versionNo: uploadForm.versionNo.trim() || undefined,
      bumpMajor: uploadForm.bumpMajor,
      changeSummary: uploadForm.changeSummary.trim() || undefined,
    })
    ElMessage.success('上传成功')
    uploadDialogVisible.value = false
    await loadAll()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    uploading.value = false
  }
}

async function handlePublish(version: DocumentVersion): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定发布版本「${version.versionNo}」？`, '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  await publishDocumentVersion(documentId.value, version.id)
  ElMessage.success('发布成功')
  await loadAll()
}

async function handleRollback(version: DocumentVersion): Promise<void> {
  const confirmed = await ElMessageBox.confirm(
    `确定由版本「${version.versionNo}」回滚生成新版本？（不会覆盖已发布版本的原文件）`,
    '系统提示',
    { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' },
  ).catch(() => false)
  if (!confirmed) {
    return
  }
  await rollbackDocumentVersion(documentId.value, version.id)
  ElMessage.success('已生成回滚版本')
  await loadAll()
}

function openPreview(fileId: number | null, fileName: string | null): void {
  if (!fileId) {
    ElMessage.warning('该版本还没有文件')
    return
  }
  previewFileId.value = fileId
  previewFileName.value = fileName ?? ''
  previewVisible.value = true
}

async function handleDownload(fileId: number | null): Promise<void> {
  if (!fileId) {
    ElMessage.warning('该版本还没有文件')
    return
  }
  const { getDownloadUrl } = await import('@/api/file')
  const info = await getDownloadUrl(fileId)
  window.open(info.url, '_blank')
}

/* ---------------------------- 扩展字段与标签 ---------------------------- */

async function saveExtFields(): Promise<void> {
  extSaving.value = true
  try {
    await saveDocumentExtFields(documentId.value, { ...extForm })
    ElMessage.success('保存成功')
    await loadAll()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    extSaving.value = false
  }
}

async function submitBindTags(): Promise<void> {
  await bindDocumentTags(documentId.value, boundTagIds.value)
  ElMessage.success('保存成功')
  await loadAll()
}

/* ------------------------------ 文档权限 ------------------------------ */

function openPermissionDialog(): void {
  permissionForm.subjectType = PermissionSubjectType.DEPT
  permissionForm.subjectId = null
  permissionForm.actions = PERMISSION_ACTIONS.map((action) => action.defaultValue)
  permissionDialogVisible.value = true
  void loadSubjects()
}

async function loadSubjects(keyword?: string): Promise<void> {
  subjectOptions.value = await listPermissionSubjects(permissionForm.subjectType, keyword).catch(() => [])
}

function handleSubjectTypeChange(): void {
  permissionForm.subjectId = null
  void loadSubjects()
}

async function submitPermission(): Promise<void> {
  if (permissionForm.subjectId === null) {
    ElMessage.error(`请选择${subjectTypeLabel(permissionForm.subjectType)}`)
    return
  }
  permissionSubmitting.value = true
  try {
    const payload = {
      targetType: 2,
      targetId: documentId.value,
      subjectType: permissionForm.subjectType,
      subjectId: permissionForm.subjectId,
    } as PermissionRulePayload
    PERMISSION_ACTIONS.forEach((action, index) => {
      payload[action.key] = permissionForm.actions[index]
    })
    await createPermissionRule(payload)
    ElMessage.success('添加成功')
    permissionDialogVisible.value = false
    await loadRules()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    permissionSubmitting.value = false
  }
}

async function handleDeleteRule(row: PermissionRule): Promise<void> {
  const confirmed = await ElMessageBox.confirm('确定删除这条权限规则？', '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  await deletePermissionRule(row.id)
  ElMessage.success('删除成功')
  await loadRules()
}

function actionValue(row: PermissionRule, key: string): number {
  return (row as unknown as Record<string, number>)[key]
}

/** 扩展字段的录入控件按字段类型切换（下拉/布尔/日期/数字/文本） */
function fieldOptions(field: DocumentExtValue): string[] {
  return field.options ?? []
}

function isSelectField(field: DocumentExtValue): boolean {
  return field.fieldType === FieldType.SELECT
}

function isBooleanField(field: DocumentExtValue): boolean {
  return field.fieldType === FieldType.BOOLEAN
}

function isNumberField(field: DocumentExtValue): boolean {
  return field.fieldType === FieldType.NUMBER
}

function isDateField(field: DocumentExtValue): boolean {
  return field.fieldType === FieldType.DATE
}

function tagTextColor(background: string | null | undefined): string {
  const value = background?.trim().replace(/^#/, '')
  if (!value || !/^(?:[\da-f]{3}|[\da-f]{6})$/i.test(value)) return '#24342f'
  const hex = value.length === 3 ? [...value].map((part) => part + part).join('') : value
  const channels = [0, 2, 4].map((index) => parseInt(hex.slice(index, index + 2), 16) / 255)
  const luminance = channels
    .map((channel) => (channel <= 0.04045 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4))
    .reduce((sum, channel, index) => sum + channel * [0.2126, 0.7152, 0.0722][index], 0)
  return luminance > 0.42 ? '#24342f' : '#ffffff'
}
</script>

<template>
  <div v-loading="loading" class="detail-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div class="card-header__left">
            <el-button link @click="router.back()">返回</el-button>
            <span class="card-header__title">文档详情（{{ detail?.docName }}）</span>
          </div>
          <div class="card-header__actions">
            <el-button v-if="access?.canEditMeta" size="small" @click="handleEdit">编辑数据</el-button>
            <el-button v-if="access?.canVoid && detail?.status === 3" size="small" @click="handleArchive">
              归档
            </el-button>
            <el-button
              v-if="access?.canVoid && (detail?.status === 4 || detail?.status === 5)"
              size="small"
              @click="handleEnable"
            >
              重新启用
            </el-button>
            <el-button
              v-if="access?.canVoid && detail && detail.status !== 4 && detail.status !== 5"
              size="small"
              type="danger"
              @click="handleVoid"
            >
              作废
            </el-button>
          </div>
        </div>
      </template>

      <div v-if="detail" class="summary">
        <div class="summary__title">
          <span class="summary__name">{{ detail.docName }}</span>
          <span class="summary__no">（{{ detail.docNo }}）</span>
          <el-tag size="small">{{ docStatusLabel(detail.status) }}</el-tag>
          <el-tag size="small" type="info">{{ accessPolicyLabel(detail.accessPolicy) }}</el-tag>
        </div>
      </div>
    </el-card>

    <el-card v-if="detail" shadow="never">
      <div class="section">
        <div class="section__title"><strong>文档摘要</strong></div>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="分类">{{ detail.categoryName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="图号">{{ detail.drawingNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="所属部门">{{ detail.deptName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="负责人">{{ detail.ownerName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="父级文档">{{ detail.parentDocName || '未绑定' }}</el-descriptions-item>
          <el-descriptions-item label="直接子级">{{ detail.childCount ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="访问策略">{{ accessPolicyLabel(detail.accessPolicy) }}</el-descriptions-item>
          <el-descriptions-item label="密级">
            {{ confidentialityLabel(detail.confidentialityLevel) }}
          </el-descriptions-item>
          <el-descriptions-item label="管控级别">{{ controlLevelLabel(detail.controlLevel) }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="section">
        <div class="section__title"><strong>当前版本</strong></div>
        <div class="current-version">
          <template v-if="detail.latestVersionNo">
            <el-tag>{{ detail.latestVersionNo }}</el-tag>
            <span class="current-version__file">{{ detail.currentFileName || '（无文件）' }}</span>
            <el-button v-if="access?.canUploadVersion" size="small" @click="openUploadVersion">上传新版本</el-button>
            <el-button
              v-if="access?.canPreview"
              size="small"
              @click="openPreview(detail.currentFileId, detail.currentFileName)"
            >
              预览当前版本
            </el-button>
            <el-button v-if="access?.canDownload" size="small" @click="handleDownload(detail.currentFileId)">
              下载当前版本
            </el-button>
          </template>
          <!-- 还没发布过任何版本：显示最新那条版本记录并标明它的状态，别让草稿版看起来像已生效 -->
          <template v-else-if="latestVersion">
            <el-tag>{{ latestVersion.versionNo }}</el-tag>
            <span class="current-version__file">{{ latestVersion.fileName || '（无文件）' }}</span>
            <el-tag size="small" type="info">{{ docVersionStatusLabel(latestVersion.status) }}</el-tag>
            <el-button v-if="access?.canUploadVersion" size="small" @click="openUploadVersion">上传新版本</el-button>
            <el-button
              v-if="access?.canPreview"
              size="small"
              @click="openPreview(latestVersion.fileId, latestVersion.fileName)"
            >
              预览当前版本
            </el-button>
            <el-button v-if="access?.canDownload" size="small" @click="handleDownload(latestVersion.fileId)">
              下载当前版本
            </el-button>
          </template>
          <template v-else>
            <span class="current-version__empty">还没有版本</span>
            <el-button v-if="access?.canUploadVersion" size="small" @click="openUploadVersion">上传初始版本</el-button>
          </template>
        </div>
      </div>

      <el-tabs v-model="activeTab">
        <el-tab-pane label="概览" name="overview">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="文档编号">{{ detail.docNo }}</el-descriptions-item>
            <el-descriptions-item label="文档名称">{{ detail.docName }}</el-descriptions-item>
            <el-descriptions-item label="来源">{{ sourceTypeLabel(detail.sourceType) }}</el-descriptions-item>
            <el-descriptions-item label="版本规则">{{ detail.versionRuleName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="关键词">{{ detail.keywords || '-' }}</el-descriptions-item>
            <el-descriptions-item label="描述">{{ detail.description || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ detail.createdAt || '-' }}</el-descriptions-item>
            <el-descriptions-item label="更新时间">{{ detail.updatedAt || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-tab-pane>

        <el-tab-pane label="版本" name="version">
          <el-table scrollbar-always-on :data="versions" border>
            <el-table-column prop="versionNo" label="版本号" width="120" />
            <el-table-column label="类型" width="110">
              <template #default="{ row }">{{ docVersionTypeLabel(row.versionType) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">{{ docVersionStatusLabel(row.status) }}</template>
            </el-table-column>
            <el-table-column label="文件" min-width="180">
              <template #default="{ row }">
                <span v-if="row.fileName">{{ row.fileName }}</span>
                <span v-else class="muted">{{ fileUploadStatusLabel(row.fileUploadStatus) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="changeSummary" label="变更说明" min-width="180" />
            <el-table-column label="发布时间" width="170">
              <template #default="{ row }">{{ row.publishTime || '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="320" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="access?.canPreview"
                  link
                  type="primary"
                  @click="openPreview(row.fileId, row.fileName)"
                >
                  预览
                </el-button>
                <el-button v-if="access?.canDownload" link type="primary" @click="handleDownload(row.fileId)">
                  下载
                </el-button>
                <el-button
                  v-if="access?.canUploadVersion && (row.status === 1 || row.status === 4) && row.fileUploadStatus === 2"
                  v-permission="'doc:document:submitApproval'"
                  link
                  type="primary"
                  @click="openSubmitApproval(row)"
                >
                  提交审核
                </el-button>
                <el-button
                  v-if="access?.canPublish && row.status !== 3 && row.status !== 2 && row.fileUploadStatus === 2"
                  link
                  type="success"
                  @click="handlePublish(row)"
                >
                  发布
                </el-button>
                <el-button
                  v-if="access?.canPublish && row.fileUploadStatus === 2"
                  link
                  type="warning"
                  @click="handleRollback(row)"
                >
                  回滚
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="权限" name="permission">
          <div class="section__note">仅按本文件配置的权限规则控制（文档级规则优先于分类级）。</div>
          <div class="tab-actions">
            <el-button
              v-if="!isReadOnlyDocument"
              v-permission="'doc:permission:add'"
              size="small"
              type="primary"
              @click="openPermissionDialog"
            >
              新增规则
            </el-button>
          </div>
          <el-table scrollbar-always-on :data="rules" border empty-text="暂无数据">
            <el-table-column label="主体类型" width="100">
              <template #default="{ row }">{{ subjectTypeLabel(row.subjectType) }}</template>
            </el-table-column>
            <el-table-column label="主体" min-width="160">
              <template #default="{ row }">{{ row.subjectName ?? '-' }}</template>
            </el-table-column>
            <el-table-column
              v-for="action in PERMISSION_ACTIONS"
              :key="action.key"
              :label="action.label"
              width="96"
            >
              <template #default="{ row }">{{ yesNoLabel(actionValue(row, action.key)) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="!isReadOnlyDocument"
                  v-permission="'doc:permission:delete'"
                  link
                  type="danger"
                  @click="handleDeleteRule(row)"
                >
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="扩展字段" name="ext">
          <template v-if="extFields.length">
            <el-form label-width="140px" class="ext-form">
              <el-form-item
                v-for="field in extFields"
                :key="field.fieldId"
                :label="field.isRequired === 1 ? `${field.fieldName} *` : field.fieldName"
              >
                <el-select
                  v-if="isSelectField(field)"
                  v-model="extForm[String(field.fieldId)]"
                  clearable
                  :disabled="!access?.canEditMeta"
                  class="full-width"
                >
                  <el-option v-for="option in fieldOptions(field)" :key="option" :label="option" :value="option" />
                </el-select>
                <el-switch
                  v-else-if="isBooleanField(field)"
                  :model-value="extForm[String(field.fieldId)] === 'true'"
                  :disabled="!access?.canEditMeta"
                  @update:model-value="(value: boolean) => (extForm[String(field.fieldId)] = String(value))"
                />
                <el-input
                  v-else
                  v-model="extForm[String(field.fieldId)]"
                  :placeholder="isNumberField(field) ? '数字' : isDateField(field) ? 'yyyy-MM-dd' : '文本'"
                  :disabled="!access?.canEditMeta"
                  class="full-width"
                />
              </el-form-item>
            </el-form>
            <el-button
              v-if="access?.canEditMeta"
              type="primary"
              :loading="extSaving"
              @click="saveExtFields"
            >
              保存
            </el-button>
          </template>
          <el-empty v-else description="当前文档暂无扩展字段" />
        </el-tab-pane>

        <el-tab-pane label="标签" name="tag">
          <template v-if="detail.tags?.length">
            <el-tag
              v-for="tag in detail.tags"
              :key="tag.id"
              class="bound-tag"
              :color="tag.color ?? undefined"
              :style="{ color: tagTextColor(tag.color) }"
            >
              {{ tag.tagName }}
            </el-tag>
          </template>
          <el-empty v-else description="当前文档尚未绑定标签" />
          <div v-if="access?.canEditMeta" class="tag-bind">
            <el-select v-model="boundTagIds" multiple clearable placeholder="选择标签" style="width: 320px">
              <el-option v-for="tag in tags" :key="tag.id" :label="tag.tagName" :value="tag.id" />
            </el-select>
            <el-button type="primary" @click="submitBindTags">绑定标签</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane label="审批流程" name="approval">
          <template v-if="approvalFlow">
            <div class="approval-bar">
              <span class="approval-bar__label">版本筛选：</span>
              <el-select v-model="approvalVersionId" placeholder="版本" style="width: 180px" @change="loadApprovalFlow">
                <el-option
                  v-for="item in approvalFlow.versions"
                  :key="item.versionId"
                  :label="item.versionNo"
                  :value="item.versionId"
                />
              </el-select>
            </div>
            <el-descriptions :column="3" border class="approval-summary">
              <el-descriptions-item label="审批状态">
                {{ docStatusLabel(approvalFlow.documentStatus) }}
              </el-descriptions-item>
              <el-descriptions-item label="流程名称">{{ approvalFlow.flowName || '-' }}</el-descriptions-item>
              <el-descriptions-item label="当前节点">{{ approvalFlow.currentNode || '-' }}</el-descriptions-item>
            </el-descriptions>
            <el-table scrollbar-always-on :data="approvalFlow.nodes" border empty-text="暂无数据">
              <el-table-column label="节点" width="140">
                <template #default="{ row }">{{ approvalActionTypeLabel(row.actionType) }}</template>
              </el-table-column>
              <el-table-column label="审批人" width="130">
                <template #default="{ row }">{{ row.operatorName || '-' }}</template>
              </el-table-column>
              <el-table-column label="结果" width="110">
                <template #default="{ row }">{{ approvalInstanceStatusLabel(row.afterStatus) }}</template>
              </el-table-column>
              <el-table-column label="审批时间" width="180">
                <template #default="{ row }">{{ row.createdAt || '-' }}</template>
              </el-table-column>
              <el-table-column label="意见" min-width="180">
                <template #default="{ row }">{{ row.commentText || '-' }}</template>
              </el-table-column>
            </el-table>
          </template>
          <el-empty v-else description="没有取到审批流程数据（可能没有「查看审批流程」权限）" />
        </el-tab-pane>

        <el-tab-pane label="审计日志" name="audit">
          <el-tabs v-model="activeLogTab">
            <el-tab-pane label="访问日志" name="access">
              <el-table scrollbar-always-on :data="accessLogs" border empty-text="暂无数据">
                <el-table-column label="操作" width="120">
                  <template #default="{ row }">{{ docAccessTypeLabel(row.accessType) }}</template>
                </el-table-column>
                <el-table-column label="操作人" width="120">
                  <template #default="{ row }">{{ row.operatorName || '-' }}</template>
                </el-table-column>
                <el-table-column label="IP" width="150">
                  <template #default="{ row }">{{ row.ip || '-' }}</template>
                </el-table-column>
                <el-table-column label="时间" width="170">
                  <template #default="{ row }">{{ row.createdAt }}</template>
                </el-table-column>
                <el-table-column label="结果" min-width="160">
                  <template #default="{ row }">
                    {{ row.resultStatus === 1 ? '成功' : '失败' }}{{ row.failReason ? `：${row.failReason}` : '' }}
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>
            <el-tab-pane label="变更日志" name="change">
              <el-table scrollbar-always-on :data="changeLogs" border empty-text="暂无数据">
                <el-table-column label="变更类型" width="120">
                  <template #default="{ row }">{{ changeTypeLabel(row.changeType) }}</template>
                </el-table-column>
                <el-table-column prop="changeSummary" label="说明" min-width="240" />
                <el-table-column label="操作人" width="120">
                  <template #default="{ row }">{{ row.operatorName || '-' }}</template>
                </el-table-column>
                <el-table-column label="时间" width="170">
                  <template #default="{ row }">{{ row.createdAt }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>
          </el-tabs>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 上传新版本 -->
    <el-dialog v-model="uploadDialogVisible" title="上传新版本" width="560px" append-to-body>
      <FileUpload @success="handleFileUploaded" />
      <ContentRecognitionDialog v-model="recognitionVisible" :result="recognitionResult"
        :categories="recognitionCategories" :can-apply="access?.canEditMeta ?? false" lock-doc-no
        @confirm="applyRecognition" />
      <div v-if="uploadedFileId" class="uploaded-file">
        已选择文件：{{ uploadedFileName }}
      </div>
      <el-form label-width="88px" class="upload-form">
        <el-form-item label="版本号">
          <el-input v-model="uploadForm.versionNo" placeholder="留空则按版本规则自动生成" />
        </el-form-item>
        <el-form-item label="变更说明">
          <el-input v-model="uploadForm.changeSummary" type="textarea" :rows="2" maxlength="1000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="submitVersion">确定</el-button>
      </template>
    </el-dialog>

    <!-- 提交审核（模块七）：确认版本与申请说明，提交后版本进入待审核 -->
    <el-dialog v-model="submitApprovalVisible" title="提交审核" width="520px" append-to-body>
      <el-form label-width="88px">
        <el-form-item label="版本号">{{ submitApprovalForm.versionNo }}</el-form-item>
        <el-form-item label="申请说明">
          <el-input
            v-model="submitApprovalForm.applyReason"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="可不填；说明本次提交的原因或要点"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="submitApprovalVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitApprovalSubmitting" @click="handleSubmitApproval">确定</el-button>
      </template>
    </el-dialog>

    <!-- 新增权限规则 -->
    <el-dialog v-model="permissionDialogVisible" title="新增权限规则" width="560px" append-to-body>
      <el-form label-width="88px">
        <el-form-item label="目标类型">
          <el-input model-value="文档（自动绑定）" disabled />
        </el-form-item>
        <el-form-item label="目标选择">
          <el-input :model-value="detail?.docName ?? ''" disabled />
        </el-form-item>
        <el-form-item label="主体类型">
          <el-select v-model="permissionForm.subjectType" class="full-width" @change="handleSubjectTypeChange">
            <el-option
              v-for="item in SUBJECT_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="主体选择">
          <el-select
            v-model="permissionForm.subjectId"
            filterable
            clearable
            :placeholder="`请选择${subjectTypeLabel(permissionForm.subjectType)}`"
            :remote="permissionForm.subjectType === PermissionSubjectType.USER"
            :remote-method="loadSubjects"
            class="full-width"
          >
            <el-option
              v-for="subject in subjectOptions"
              :key="subject.id"
              :label="subject.code ? `${subject.name}（${subject.code}）` : subject.name"
              :value="subject.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="权限动作">
          <PermissionActionList v-model="permissionForm.actions" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="permissionDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="permissionSubmitting" @click="submitPermission">添加</el-button>
      </template>
    </el-dialog>

    <FilePreviewDialog v-model="previewVisible" :file-id="previewFileId" :file-name="previewFileName" />
  </div>
</template>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-header__left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.card-header__title {
  font-size: 15px;
  font-weight: 600;
}

.card-header__actions {
  display: flex;
  gap: 8px;
}

.summary__name {
  font-size: 16px;
  font-weight: 600;
}

.summary__no {
  margin-right: 8px;
  color: var(--el-text-color-secondary);
}

.section {
  margin-bottom: 16px;
}

.section__title {
  margin-bottom: 10px;
}

.section__note {
  margin-bottom: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.current-version {
  display: flex;
  align-items: center;
  gap: 12px;
}

.approval-bar {
  display: flex;
  align-items: center;
  margin-bottom: 12px;
}

.approval-bar__label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.approval-summary {
  margin-bottom: 12px;
}

.current-version__file {
  color: var(--el-text-color-regular);
}

.current-version__empty {
  color: var(--el-text-color-secondary);
}

.tab-actions {
  margin-bottom: 8px;
}

.ext-form {
  max-width: 640px;
}

.tag-bind {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.bound-tag {
  margin-right: 6px;
}

:deep(.tag-bind .el-tag__content) {
  color: var(--ink-900);
  font-weight: 600;
}

.uploaded-file {
  margin: 8px 0;
  font-size: 13px;
  color: var(--el-color-success);
}

.upload-form {
  margin-top: 12px;
}

.muted {
  color: var(--el-text-color-secondary);
}

.full-width {
  width: 100%;
}
</style>
