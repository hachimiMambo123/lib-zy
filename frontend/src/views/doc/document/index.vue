<script setup lang="ts">
import { computed, onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'

import {
  archiveDocument,
  createDocument,
  deleteDocument,
  enableDocument,
  getCategoryTree,
  getDocument,
  getOwnerOptions,
  listCategoryFields,
  listTags,
  listVersionRuleOptions,
  pageDocuments,
  updateDocument,
  uploadDocumentVersion,
  voidDocument,
} from '@/api/document'
import { recognizeFileContent } from '@/api/file'
import FilterLayout from '@/components/FilterLayout.vue'
import FileUpload from '@/components/FileUpload.vue'
import ContentRecognitionDialog from '@/components/ContentRecognitionDialog.vue'
import { getDeptTree } from '@/api/system'
import {
  ACCESS_POLICY_OPTIONS,
  CONFIDENTIALITY_OPTIONS,
  CONTROL_LEVEL_OPTIONS,
  DOC_STATUS_OPTIONS,
  SOURCE_TYPE_OPTIONS,
  accessPolicyLabel,
  docStatusLabel,
} from '@/constants/document'
import type {
 CategoryNode, Tag, VersionRuleOption } from '@/types/document-config'
import type { DeptNode } from '@/types/system'
import type {
 DocumentPayload, DocumentRow } from '@/types/document'
import type { ContentRecognition, FileObject } from '@/types/file'

/**
 * 文档台账（需求 M05-001 ~ M05-007）。
 *
 * 页面结构：
 *   - 左侧「分类目录」卡片：搜索分类 + 分类树；
 *   - 右侧：刷新、高级筛选、新增文档按钮；筛选：编号、名称、图号、负责人、部门、状态（+ 扩展字段）；
 *   - 列表列：状态、编号、名称、图号、父级文档、直接子级、分类、所属部门、负责人、访问策略、
 *     版本、扩展字段、更新时间（+ 操作）；
 *   - 行操作：详情、编辑、归档/作废/重新启用、删除（按后端返回的可用动作控制显隐）。
 *
 * 扩展字段：扩展字段按"一列汇总 + 高级筛选里按字段筛选"实现。
 */
defineOptions({ name: 'DocDocumentIndex' })

const router = useRouter()
const route = useRoute()

const loading = ref(false)
const tableData = ref<DocumentRow[]>([])
const total = ref(0)
const categoryTree = ref<CategoryNode[]>([])
const treeRef = ref()
const selectedCategoryId = ref<number | null>(null)
const advancedVisible = ref(false)
const extFilterRows = ref<Array<{ fieldCode: string; value: string }>>([])
const extFieldOptions = ref<Array<{ fieldCode: string; fieldName: string }>>([])
const filterExpanded = ref(false)
const moreActive = computed(
  () =>
    [query.status, query.drawingNo, query.ownerUserId, query.deptId].filter(
      (value) => value !== null && value !== '',
    ).length,
)

const query = reactive({
  pageNum: 1,
  pageSize: 20,
  docNo: '',
  docName: '',
  drawingNo: '',
  ownerUserId: null as number | null,
  deptId: null as number | null,
  status: null as number | null,
})

const ownerOptions = ref<Array<{ id: number; realName: string; username: string }>>([])
const deptOptions = ref<Array<{ id: number; label: string }>>([])
const deptFormOptions = ref<Array<{ id: number; label: string; disabled: boolean }>>([])

onMounted(async () => {
  await loadDeptOptions()
  await loadDocuments()
  await openEditFromQuery()
})

onActivated(() => {
  void loadTree()
})

/**
 * 详情页的「编辑数据」跳到本页并带 `?edit=<文档ID>`（编辑表单只在这一处维护，详情页不另做一套）。
 *
 * 打开后把这个参数摘掉：留着的话用户关掉抽屉再刷新页面，抽屉会自己又弹出来。
 */
async function openEditFromQuery(): Promise<void> {
  const editId = Number(route.query.edit)
  if (!Number.isInteger(editId) || editId <= 0) {
    return
  }
  await router.replace({ path: route.path })
  try {
    await openEdit(editId)
  } catch {
    // 取不到文档（不存在或没有权限）：提示已由 axios 拦截器给出，不再打开抽屉
  }
}

/**
 * 左侧「分类目录」面板每次页面激活时刷新，避免 keep-alive 保留权限恢复前的空树。
 * 没有查看权限时仍静默留空，不在用户未操作时弹权限提示。
 */
async function loadTree(): Promise<void> {
  try {
    categoryTree.value = await getCategoryTree({ silent: true })
  } catch {
    categoryTree.value = []
  }
}

/** 部门筛选项：同上，没有部门查看权限时下拉留空 */
async function loadDeptOptions(): Promise<void> {
  try {
    const tree = await getDeptTree({ silent: true })
    const flat: Array<{ id: number; label: string }> = []
    const formFlat: Array<{ id: number; label: string; disabled: boolean }> = []
    const walk = (nodes: DeptNode[], depth: number): void => {
      for (const node of nodes) {
        flat.push({ id: node.id, label: `${'—'.repeat(depth)}${node.deptName}` })
        formFlat.push({
          id: node.id,
          label: node.deptName,
          disabled: Boolean(node.children?.length) && node.parentId !== 0,
        })
        if (node.children?.length) {
          walk(node.children, depth + 1)
        }
      }
    }
    walk(tree, 0)
    deptOptions.value = flat
    deptFormOptions.value = formFlat
  } catch {
    deptOptions.value = []
    deptFormOptions.value = []
  }
}

/** 收集选中分类及其下级（左侧目录按子树过滤） */
function collectCategoryIds(node: CategoryNode): number[] {
  const ids = [node.id]
  for (const child of node.children ?? []) {
    ids.push(...collectCategoryIds(child))
  }
  return ids
}

function handleNodeClick(data: CategoryNode): void {
  selectedCategoryId.value = data.id
  treeRef.value?.setCurrentKey(data.id)
  query.pageNum = 1
  void loadDocuments()
  void loadExtFieldOptions(data.id)
}

function clearCategory(): void {
  selectedCategoryId.value = null
  treeRef.value?.setCurrentKey(null)
  extFieldOptions.value = []
  extFilterRows.value = []
  query.pageNum = 1
  void loadDocuments()
}

async function loadExtFieldOptions(categoryId: number): Promise<void> {
  try {
    // 台账的扩展字段筛选按"该分类的生效字段里可搜索的那些"给选项（模块四的字段定义接口）
    const categoryFields = await listCategoryFields(categoryId)
    extFieldOptions.value = categoryFields
      .filter((field) => field.status === 1 && field.isSearchable === 1)
      .map((field) => ({ fieldCode: field.fieldCode, fieldName: field.fieldName }))
  } catch {
    extFieldOptions.value = []
  }
}

function findNode(nodes: CategoryNode[], id: number): CategoryNode | null {
  for (const node of nodes) {
    if (node.id === id) {
      return node
    }
    const found = node.children?.length ? findNode(node.children, id) : null
    if (found) {
      return found
    }
  }
  return null
}

async function loadDocuments(): Promise<void> {
  loading.value = true
  try {
    const selected = selectedCategoryId.value
    const result = await pageDocuments({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      categoryIds: selected === null ? undefined : collectCategoryIds(findNode(categoryTree.value, selected) ?? { id: selected } as CategoryNode),
      docNo: query.docNo.trim() || undefined,
      docName: query.docName.trim() || undefined,
      drawingNo: query.drawingNo.trim() || undefined,
      ownerUserId: query.ownerUserId,
      deptId: query.deptId,
      status: query.status,
      extFilters: extFilterRows.value.filter((row) => row.fieldCode && row.value),
    })
    tableData.value = result.records
    total.value = result.total
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function handleSearch(): void {
  query.pageNum = 1
  void loadDocuments()
}

function handleReset(): void {
  query.docNo = ''
  query.docName = ''
  query.drawingNo = ''
  query.ownerUserId = null
  query.deptId = null
  query.status = null
  filterExpanded.value = false
  extFilterRows.value = []
  selectedCategoryId.value = null
  treeRef.value?.setCurrentKey(null)
  handleSearch()
}

async function searchOwners(keyword: string): Promise<void> {
  try {
    // 文档模块自己的负责人候选接口（不依赖 system:user:view，普通用户也能搜到人），
    // 返回主体结构 { id, name, code }：name 是姓名、code 是登录账号
    const subjects = await getOwnerOptions(keyword)
    ownerOptions.value = subjects.map((item) => ({
      id: item.id,
      realName: item.name,
      username: item.code ?? '',
    }))
  } catch {
    ownerOptions.value = []
  }
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增文档')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const tagOptions = ref<Tag[]>([])
const versionRuleOptions = ref<VersionRuleOption[]>([])
const categoryFlatOptions = ref<Array<{ id: number; label: string; disabled: boolean }>>([])
const parentDocumentOptions = ref<Array<{ id: number; docNo: string; docName: string }>>([])
const pendingInitialFile = ref<FileObject | null>(null)
const replaceInitialFile = ref(false)
const recognitionVisible = ref(false)
const recognitionResult = ref<ContentRecognition | null>(null)

const form = reactive({
  docNo: '',
  docName: '',
  drawingNo: '',
  categoryId: null as number | null,
  deptId: null as number | null,
  ownerUserId: null as number | null,
  versionRuleId: null as number | null,
  tagIds: [] as number[],
  parentDocumentId: null as number | null,
  accessPolicy: 2,
  confidentialityLevel: 1,
  controlLevel: 1,
  sourceType: 1,
  keywords: '',
  description: '',
  effectiveDate: '' as string,
})

const rules: FormRules = {
  docNo: [
    { required: true, message: '请输入文档编号', trigger: 'blur' },
    { max: 128, message: '文档编号不能超过 128 个字符', trigger: 'blur' },
  ],
  docName: [
    { required: true, message: '请输入文档名称', trigger: 'blur' },
    { max: 255, message: '文档名称不能超过 255 个字符', trigger: 'blur' },
  ],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
}

function flattenCategories(): void {
  const flat: Array<{ id: number; label: string; disabled: boolean }> = []
  const walk = (nodes: CategoryNode[]): void => {
    for (const node of nodes) {
      if (node.status === 1) {
        flat.push({ id: node.id, label: node.categoryName, disabled: Boolean(node.children?.length) })
      }
      if (node.children?.length) {
        walk(node.children)
      }
    }
  }
  walk(categoryTree.value)
  categoryFlatOptions.value = flat
}

async function openCreate(): Promise<void> {
  editingId.value = null
  drawerTitle.value = '新增文档'
  Object.assign(form, {
    docNo: '', docName: '', drawingNo: '', categoryId: null, deptId: null,
    ownerUserId: null, versionRuleId: null, tagIds: [], parentDocumentId: null,
    accessPolicy: 2, confidentialityLevel: 1, controlLevel: 1, sourceType: 1, keywords: '', description: '',
    effectiveDate: '',
  })
  pendingInitialFile.value = null
  replaceInitialFile.value = false
  drawerVisible.value = true
  formRef.value?.clearValidate()
  flattenCategories()
  if (selectedCategoryId.value !== null
      && categoryFlatOptions.value.some((item) => item.id === selectedCategoryId.value && !item.disabled)) {
    form.categoryId = selectedCategoryId.value
  }
  if (query.deptId !== null && deptFormOptions.value.some((item) => item.id === query.deptId && !item.disabled)) {
    form.deptId = query.deptId
  }
  await Promise.all([loadTagOptions(), loadVersionRuleOptions(), loadParentDocumentOptions()])
}

/**
 * 打开编辑抽屉：按文档 ID 取详情填表单。
 *
 * 从 ID 统一取一次详情，而不是"列表行 + 再补一次详情"：台账行上没有版本规则、标签、关键词、
 * 描述这些字段（详情接口全都有），而详情页的「编辑数据」跳回来时手里也只有 ID。
 */
async function openEdit(id: number): Promise<void> {
  const detail = await getDocument(id)
  editingId.value = id
  drawerTitle.value = '编辑文档'
  Object.assign(form, {
    docNo: detail.docNo,
    docName: detail.docName,
    drawingNo: detail.drawingNo ?? '',
    categoryId: detail.categoryId,
    deptId: detail.deptId,
    ownerUserId: detail.ownerUserId,
    versionRuleId: detail.versionRuleId,
    tagIds: (detail.tags ?? []).map((tag) => tag.id),
    parentDocumentId: detail.parentDocumentId,
    accessPolicy: detail.accessPolicy,
    confidentialityLevel: detail.confidentialityLevel,
    controlLevel: detail.controlLevel,
    sourceType: detail.sourceType,
    keywords: detail.keywords ?? '',
    description: detail.description ?? '',
    effectiveDate: detail.effectiveDate ?? '',
  })
  drawerVisible.value = true
  formRef.value?.clearValidate()
  flattenCategories()
  await Promise.all([loadTagOptions(), loadVersionRuleOptions(), loadParentDocumentOptions()])
}

/** 父级文档候选项：取最近的一批文档（父级关联只用于资料关联，不做全量搜索） */
async function loadParentDocumentOptions(): Promise<void> {
  try {
    const result = await pageDocuments({ pageNum: 1, pageSize: 50 })
    parentDocumentOptions.value = result.records.map((row) => ({
      id: row.id,
      docNo: row.docNo,
      docName: row.docName,
    }))
  } catch {
    parentDocumentOptions.value = []
  }
}

async function loadTagOptions(): Promise<void> {
  try {
    tagOptions.value = await listTags()
  } catch {
    tagOptions.value = []
  }
}

async function loadVersionRuleOptions(): Promise<void> {
  try {
    versionRuleOptions.value = await listVersionRuleOptions()
  } catch {
    versionRuleOptions.value = []
  }
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  const payload: DocumentPayload = {
    docNo: form.docNo.trim(),
    docName: form.docName.trim(),
    drawingNo: form.drawingNo.trim(),
    categoryId: form.categoryId as number,
    deptId: form.deptId,
    ownerUserId: form.ownerUserId,
    versionRuleId: form.versionRuleId,
    tagIds: form.tagIds,
    parentDocumentId: form.parentDocumentId,
    accessPolicy: form.accessPolicy,
    confidentialityLevel: form.confidentialityLevel,
    controlLevel: form.controlLevel,
    sourceType: form.sourceType,
    keywords: form.keywords.trim(),
    description: form.description.trim(),
    effectiveDate: form.effectiveDate || undefined,
  }
  submitting.value = true
  try {
    if (editingId.value === null) {
      const id = await createDocument(payload)
      ElMessage.success('新增成功')
      if (pendingInitialFile.value) {
        try {
          await uploadDocumentVersion(id, { fileId: pendingInitialFile.value.id })
          ElMessage.success('初始版本已登记')
        } catch {
          ElMessage.warning('文档已创建，但初始版本登记失败；请进入文档详情重新上传文件。')
        }
      }
      drawerVisible.value = false
      await loadDocuments()
      void router.push(`/doc/document-detail/${id}`)
    } else {
      await updateDocument(editingId.value, payload)
      ElMessage.success('保存成功')
      drawerVisible.value = false
      await loadDocuments()
    }
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleInitialFileUploaded(file: FileObject): Promise<void> {
  pendingInitialFile.value = file
  replaceInitialFile.value = false
  try {
    recognitionResult.value = await recognizeFileContent(file.id)
  } catch {
    recognitionResult.value = { fileId: file.id, docName: file.originalFileName.replace(/\.[^.]+$/, ''),
      docNo: null, effectiveDate: null, suggestedCategoryId: null, suggestedCategoryName: null,
      message: '文件已上传，但内容识别失败。请手动填写文档信息。' }
  }
  recognitionVisible.value = true
}

function applyRecognition(value: ContentRecognition): void {
  // Confirmation copies suggestions into the unsaved form; the ordinary Save action persists them.
  if (value.docName) form.docName = value.docName
  if (value.docNo) form.docNo = value.docNo
  if (value.effectiveDate) form.effectiveDate = `${value.effectiveDate}T00:00:00`
  if (value.suggestedCategoryId && categoryFlatOptions.value.some((item) => item.id === value.suggestedCategoryId && !item.disabled)) {
    form.categoryId = value.suggestedCategoryId
  }
  recognitionVisible.value = false
}

/* ---------------------------- 状态与删除 ---------------------------- */

async function handleArchive(row: DocumentRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定归档文档「${row.docName}」？`, '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await archiveDocument(row.id)
    ElMessage.success('归档成功')
    await loadDocuments()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleVoid(row: DocumentRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定作废文档「${row.docName}」？`, '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await voidDocument(row.id)
    ElMessage.success('作废成功')
    await loadDocuments()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleEnable(row: DocumentRow): Promise<void> {
  try {
    await enableDocument(row.id)
    ElMessage.success('启用成功')
    await loadDocuments()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleDelete(row: DocumentRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除文档「${row.docName}」？只有草稿可以删除。`, '系统提示', {
    type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteDocument(row.id)
    ElMessage.success('删除成功')
    await loadDocuments()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

function openDetail(row: DocumentRow): void {
  void router.push(`/doc/document-detail/${row.id}`)
}
</script>

<template>
  <div class="document-page">
    <el-card class="document-page__tree" shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-header__title">分类目录</span>
          <el-button size="small" @click="clearCategory">全部</el-button>
        </div>
      </template>
      <el-tree
        ref="treeRef"
        :data="categoryTree"
        node-key="id"
        default-expand-all
        highlight-current
        :expand-on-click-node="false"
        @node-click="handleNodeClick"
      >
        <template #default="{ data }">
          <span :class="{ 'node-disabled': data.status === 0 }">{{ data.categoryName }}</span>
        </template>
      </el-tree>
    </el-card>

    <el-card class="document-page__list" shadow="never">
      <FilterLayout
        v-model:expanded="filterExpanded"
        title="文档列表"
        has-more
        :more-active="moreActive"
        @search="handleSearch"
        @reset="handleReset"
      >
        <template #toolbar>
          <el-button v-permission="'doc:document:add'" type="primary" @click="openCreate">新增文档</el-button>
          <el-button @click="advancedVisible = !advancedVisible">扩展字段</el-button>
        </template>

        <template #primary>
          <el-form-item label="编号">
            <el-input v-model="query.docNo" clearable />
          </el-form-item>
          <el-form-item label="名称">
            <el-input v-model="query.docName" clearable />
          </el-form-item>
        </template>

        <template #more>
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable placeholder="全部">
              <el-option
                v-for="item in DOC_STATUS_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="图号">
            <el-input v-model="query.drawingNo" clearable />
          </el-form-item>
          <el-form-item label="负责人">
            <el-select
              v-model="query.ownerUserId"
              filterable
              remote
              clearable
              placeholder="请选择负责人"
              :remote-method="searchOwners"
            >
              <el-option
                v-for="user in ownerOptions"
                :key="user.id"
                :label="`${user.realName} / ${user.username}`"
                :value="user.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="部门">
            <el-select v-model="query.deptId" clearable placeholder="请选择部门">
              <el-option v-for="dept in deptOptions" :key="dept.id" :label="dept.label" :value="dept.id" />
            </el-select>
          </el-form-item>
        </template>
      </FilterLayout>

      <!-- 高级筛选：扩展字段按"字段 + 值"组合过滤（需求 M05-001） -->
      <div v-if="advancedVisible" class="advanced-bar">
        <template v-if="selectedCategoryId === null">
          <span class="advanced-bar__hint">先在左侧选择分类，才能按该分类的扩展字段筛选</span>
        </template>
        <template v-else>
          <div v-for="(row, index) in extFilterRows" :key="index" class="advanced-bar__row">
            <el-select v-model="row.fieldCode" placeholder="选择扩展字段" style="width: 180px">
              <el-option
                v-for="field in extFieldOptions"
                :key="field.fieldCode"
                :label="field.fieldName"
                :value="field.fieldCode"
              />
            </el-select>
            <el-input v-model="row.value" placeholder="字段值（模糊匹配）" style="width: 200px" />
            <el-button link type="danger" @click="extFilterRows.splice(index, 1)">删除</el-button>
          </div>
          <el-button size="small" @click="extFilterRows.push({ fieldCode: '', value: '' })">
            添加扩展字段条件
          </el-button>
        </template>
      </div>

      <el-table scrollbar-always-on v-loading="loading" :data="tableData" height="100%" border>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ docStatusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="docNo" label="编号" min-width="150" />
        <el-table-column label="名称" min-width="180">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">{{ row.docName }}</el-button>
          </template>
        </el-table-column>
        <el-table-column label="图号" width="120">
          <template #default="{ row }">{{ row.drawingNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="父级文档" min-width="140">
          <template #default="{ row }">{{ row.parentDocName || '-' }}</template>
        </el-table-column>
        <el-table-column label="直接子级" width="90">
          <template #default="{ row }">{{ row.childCount ?? 0 }}</template>
        </el-table-column>
        <el-table-column label="分类" width="130">
          <template #default="{ row }">{{ row.categoryName || '-' }}</template>
        </el-table-column>
        <el-table-column label="所属部门" width="120">
          <template #default="{ row }">{{ row.deptName || '-' }}</template>
        </el-table-column>
        <el-table-column label="负责人" width="110">
          <template #default="{ row }">{{ row.ownerName || '-' }}</template>
        </el-table-column>
        <el-table-column label="访问策略" width="110">
          <template #default="{ row }">{{ accessPolicyLabel(row.accessPolicy) }}</template>
        </el-table-column>
        <el-table-column label="版本" width="90">
          <template #default="{ row }">{{ row.latestVersionNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="扩展字段" min-width="160">
          <template #default="{ row }">
            <span v-if="!row.extValues?.length">-</span>
            <el-tag v-for="item in row.extValues" :key="item" size="small" class="ext-tag">{{ item }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ row.updatedAt || row.createdAt || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-permission="'doc:document:edit'" link type="primary" @click="openEdit(row.id)">编辑</el-button>
            <el-button
              v-if="row.status === 3"
              v-permission="'doc:document:archive'"
              link
              type="warning"
              @click="handleArchive(row)"
            >
              归档
            </el-button>
            <el-button
              v-else-if="row.status === 4 || row.status === 5"
              v-permission="'doc:document:enable'"
              link
              type="success"
              @click="handleEnable(row)"
            >
              启用
            </el-button>
            <el-button
              v-else
              v-permission="'doc:document:void'"
              link
              type="warning"
              @click="handleVoid(row)"
            >
              作废
            </el-button>
            <el-button
              v-if="row.status === 1"
              v-permission="'doc:document:delete'"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pagination"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="loadDocuments"
        @size-change="handleSearch"
      />
    </el-card>

    <!-- 新增 / 编辑文档：字段与抽屉一一对应 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="560px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="文档编号" prop="docNo">
          <el-input v-model="form.docNo" maxlength="128" :disabled="editingId !== null" />
        </el-form-item>
        <el-form-item label="文档名称" prop="docName">
          <el-input v-model="form.docName" maxlength="255" />
        </el-form-item>
        <el-form-item label="图号">
          <el-input v-model="form.drawingNo" maxlength="128" />
        </el-form-item>
        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" filterable class="full-width" placeholder="请选择分类">
            <el-option
              v-for="item in categoryFlatOptions"
              :key="item.id"
              :label="item.label"
              :value="item.id"
              :disabled="editingId === null && item.disabled"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="负责人">
          <el-select
            v-model="form.ownerUserId"
            filterable
            remote
            clearable
            placeholder="请选择负责人"
            :remote-method="searchOwners"
            class="full-width"
          >
            <el-option
              v-for="user in ownerOptions"
              :key="user.id"
              :label="`${user.realName} / ${user.username}`"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="版本规则">
          <el-select v-model="form.versionRuleId" clearable placeholder="请选择版本规则" class="full-width">
            <el-option
              v-for="rule in versionRuleOptions"
              :key="rule.id"
              :label="rule.ruleName"
              :value="rule.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="标签">
          <el-select v-model="form.tagIds" multiple clearable placeholder="请选择标签" class="full-width">
            <el-option v-for="tag in tagOptions" :key="tag.id" :label="tag.tagName" :value="tag.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属部门">
          <el-select v-model="form.deptId" clearable placeholder="请选择部门" class="full-width">
            <el-option
              v-for="dept in deptFormOptions"
              :key="dept.id"
              :label="dept.label"
              :value="dept.id"
              :disabled="editingId === null && dept.disabled"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="父级文档">
          <el-select v-model="form.parentDocumentId" filterable clearable placeholder="请选择父级文档"
                     class="full-width">
            <el-option
              v-for="doc in parentDocumentOptions"
              :key="doc.id"
              :label="`${doc.docNo} ${doc.docName}`"
              :value="doc.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="访问策略">
          <el-select v-model="form.accessPolicy" class="full-width">
            <el-option
              v-for="item in ACCESS_POLICY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="密级">
          <el-select v-model="form.confidentialityLevel" class="full-width">
            <el-option
              v-for="item in CONFIDENTIALITY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="管控级别">
          <el-select v-model="form.controlLevel" class="full-width">
            <el-option
              v-for="item in CONTROL_LEVEL_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="来源类型">
          <el-select v-model="form.sourceType" class="full-width">
            <el-option
              v-for="item in SOURCE_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="form.keywords" maxlength="500" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
        <el-form-item v-if="editingId === null" label="上传文件">
          <div v-if="pendingInitialFile" class="initial-file">
            <div class="initial-file__name"><el-icon><Document /></el-icon>{{ pendingInitialFile.originalFileName }}</div>
            <div class="initial-file__meta">已上传 · {{ (pendingInitialFile.fileSize / 1024 / 1024).toFixed(2) }} MB</div>
            <div class="initial-file__hint">点击下方“确定”保存文档时，此文件会登记为初始版本。</div>
            <div class="initial-file__actions">
              <el-button size="small" @click="replaceInitialFile = !replaceInitialFile">
                {{ replaceInitialFile ? '取消更换' : '更换文件' }}
              </el-button>
              <el-button size="small" type="danger" @click="pendingInitialFile = null; replaceInitialFile = false">移除</el-button>
            </div>
            <FileUpload v-if="replaceInitialFile" @success="handleInitialFileUploaded" />
          </div>
          <FileUpload v-else @success="handleInitialFileUploaded" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-drawer>
    <ContentRecognitionDialog v-model="recognitionVisible" :result="recognitionResult"
      :categories="categoryFlatOptions.map(item => ({ id: item.id, label: item.label }))" @confirm="applyRecognition" />
  </div>
</template>

<style scoped>
.initial-file { width: 100%; padding: 12px; border: 1px solid var(--el-border-color); border-radius: 6px; }
.initial-file__name { display: flex; align-items: center; gap: 8px; overflow-wrap: anywhere; color: var(--el-text-color-primary); }
.initial-file__meta { margin: 6px 0 10px 24px; color: var(--el-color-success); font-size: 12px; }
.initial-file__hint { margin: 0 0 10px 24px; color: var(--el-text-color-secondary); font-size: 12px; }
.initial-file__actions { display: flex; align-items: center; gap: 10px; }
</style>

<style scoped>
.document-page {
  display: flex;
  gap: 12px;
  align-items: stretch;
}

.document-page__tree {
  position: sticky;
  top: 0;
  display: flex;
  flex: 0 0 240px;
  flex-direction: column;
  max-height: calc(100vh - 174px);
}

.document-page__tree :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  overflow: auto;
  overscroll-behavior: contain;
}

.document-page__list {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  height: calc(100vh - 174px);
}

.document-page__list :deep(.el-card__body) {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.document-page__list :deep(.el-table) {
  flex: 1;
  min-height: 0;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-header__title {
  font-size: 15px;
  font-weight: 600;
}

.filter-bar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.filter-bar :deep(.el-form-item) {
  margin-bottom: 8px;
}

.advanced-bar {
  margin-bottom: 10px;
  padding: 8px 10px;
  background: var(--el-fill-color-lighter);
  border-radius: 4px;
}

.advanced-bar__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.advanced-bar__hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.ext-tag {
  margin-right: 4px;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.node-disabled {
  color: var(--el-text-color-disabled);
}

.full-width {
  width: 100%;
}

@media (max-width: 1180px) {
  .document-page {
    display: block;
  }

  .document-page__tree {
    position: static;
    max-height: 320px;
    margin-bottom: 12px;
  }

  .document-page__list {
    min-height: 480px;
  }
}
</style>
