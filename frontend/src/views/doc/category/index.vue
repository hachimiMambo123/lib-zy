<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import {
  createCategory,
  createCategoryField,
  createCategoryPermission,
  deleteCategory,
  deleteCategoryField,
  deleteCategoryPermission,
  getCategory,
  getCategoryTree,
  listCategoryFields,
  listCategoryPermissions,
  listPermissionSubjects,
  listVersionRuleOptions,
  updateCategory,
  updateCategoryField,
  updateCategoryFieldStatus,
} from '@/api/document'
import {
  FIELD_TYPE_OPTIONS,
  FieldType,
  PERMISSION_ACTIONS,
  PermissionSubjectType,
  SUBJECT_TYPE_OPTIONS,
  fieldTypeLabel,
  subjectTypeLabel,
  yesNoLabel,
} from '@/constants/document'
import { statusLabel } from '@/constants/system'
import PermissionActionList from '@/components/PermissionActionList.vue'
import type {
  CategoryDetail,
  CategoryField,
  CategoryNode,
  PermissionRule,
  PermissionRulePayload,
  PermissionSubject,
  VersionRuleOption,
} from '@/types/document-config'

/**
 * 分类管理（需求 M04-001 ~ M04-009）。
 *
 * 页面结构：
 *   - 左侧「分类树」卡片：新增分类按钮 + 分类树（节点显示分类名称与编码）；
 *   - 右侧「分类详情」卡片：标题为「名称(ID: x)」，按钮依次为
 *     新增子类、添加权限、编辑、新增自定义字段、删除；
 *     下面是基础信息（分类编码、版本规则、状态、排序）、「扩展字段」表格（本级可维护、继承只读）、
 *     「当前权限」表格（主体类型 / 主体 / 查看 / 下载 / 上传版本 / 编辑元数据 / 发布 / 可审核 / 作废归档）；
 *   - 四个弹窗的字段与文案保持统一：新增/编辑分类、新增权限规则、新增/编辑扩展字段。
 *
 * 服务端口径（系统看不到、由后端给出明确原因）：
 *   - 删除要满足"无下级分类、无文档归属"；停用要满足"没有启用中的子分类"；
 *   - 继承字段只读，编辑 / 启停 / 删除都只对本级字段生效；
 *   - 已录过值的扩展字段拒绝删除，提示改为停用。
 */
defineOptions({ name: 'DocCategoryIndex' })

const treeLoading = ref(false)
const categoryTree = ref<CategoryNode[]>([])
const treeRef = ref()
const selectedId = ref<number | null>(null)
const detail = ref<CategoryDetail | null>(null)
const detailLoading = ref(false)

const fields = ref<CategoryField[]>([])
const rules = ref<PermissionRule[]>([])
const versionRuleOptions = ref<VersionRuleOption[]>([])

onMounted(async () => {
  await loadVersionRules()
  await loadTree()
})

async function loadTree(keepSelection = true): Promise<void> {
  treeLoading.value = true
  try {
    categoryTree.value = await getCategoryTree()
    if (keepSelection && selectedId.value !== null && findNode(categoryTree.value, selectedId.value)) {
      await selectCategory(selectedId.value)
      return
    }
    const first = categoryTree.value[0]
    if (first) {
      await selectCategory(first.id)
    } else {
      selectedId.value = null
      detail.value = null
      fields.value = []
      rules.value = []
    }
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    treeLoading.value = false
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

function handleNodeClick(data: CategoryNode): void {
  void selectCategory(data.id)
}

async function selectCategory(id: number): Promise<void> {
  selectedId.value = id
  treeRef.value?.setCurrentKey(id)
  detailLoading.value = true
  try {
    detail.value = await getCategory(id)
    await loadDetailSections(id)
  } catch {
    detail.value = null
    fields.value = []
    rules.value = []
  } finally {
    detailLoading.value = false
  }
}

async function loadDetailSections(id: number): Promise<void> {
  const [fieldList, ruleList] = await Promise.all([listCategoryFields(id), listCategoryPermissions(id)])
  fields.value = fieldList
  rules.value = ruleList
}

async function loadVersionRules(): Promise<void> {
  try {
    versionRuleOptions.value = await listVersionRuleOptions()
  } catch {
    versionRuleOptions.value = []
  }
}

/* ---------------------------- 新增 / 编辑分类 ---------------------------- */

const categoryDialogVisible = ref(false)
const categoryDialogTitle = ref('新增分类')
const categorySubmitting = ref(false)
const editingCategoryId = ref<number | null>(null)
const categoryFormRef = ref<FormInstance>()

const categoryForm = reactive({
  parentId: 0,
  parentName: '根分类',
  categoryName: '',
  categoryCode: '',
  versionRuleId: null as number | null,
  sortNo: 0,
  status: 1,
})

/** 与后端 DTO 同一套规则（长度按列宽），前端先挡一次，服务端仍会再校验 */
const categoryRules: FormRules = {
  categoryName: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 128, message: '分类名称不能超过 128 个字符', trigger: 'blur' },
  ],
  categoryCode: [
    { required: true, message: '请输入分类编码', trigger: 'blur' },
    { max: 64, message: '分类编码不能超过 64 个字符', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_-]+$/,
      message: '分类编码只能包含字母、数字、下划线和中划线',
      trigger: 'blur',
    },
  ],
}

/** 「新增分类」按钮：新增根分类 */
function openCreateRoot(): void {
  openCategoryDialog(0, '根分类', '新增分类')
}

/** 「新增子类」按钮：在当前选中分类下新增 */
function openCreateChild(): void {
  if (!detail.value) {
    return
  }
  openCategoryDialog(detail.value.id, detail.value.categoryName, '新增分类')
}

function openCategoryDialog(parentId: number, parentName: string, title: string): void {
  editingCategoryId.value = null
  categoryDialogTitle.value = title
  categoryForm.parentId = parentId
  categoryForm.parentName = parentName
  categoryForm.categoryName = ''
  categoryForm.categoryCode = ''
  categoryForm.versionRuleId = null
  categoryForm.sortNo = 0
  categoryForm.status = 1
  categoryDialogVisible.value = true
  categoryFormRef.value?.clearValidate()
}

function openEditCategory(): void {
  if (!detail.value) {
    return
  }
  editingCategoryId.value = detail.value.id
  categoryDialogTitle.value = '编辑分类'
  categoryForm.parentId = detail.value.parentId
  categoryForm.parentName = detail.value.parentName
  categoryForm.categoryName = detail.value.categoryName
  categoryForm.categoryCode = detail.value.categoryCode
  categoryForm.versionRuleId = detail.value.versionRuleId
  categoryForm.sortNo = detail.value.sortNo
  categoryForm.status = detail.value.status
  categoryDialogVisible.value = true
  categoryFormRef.value?.clearValidate()
}

async function submitCategory(): Promise<void> {
  if (!categoryFormRef.value) {
    return
  }
  const valid = await categoryFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  const payload = {
    parentId: categoryForm.parentId,
    categoryName: categoryForm.categoryName.trim(),
    categoryCode: categoryForm.categoryCode.trim(),
    versionRuleId: categoryForm.versionRuleId,
    sortNo: categoryForm.sortNo,
    status: categoryForm.status,
  }

  categorySubmitting.value = true
  try {
    if (editingCategoryId.value === null) {
      await createCategory(payload)
      ElMessage.success('新增成功')
    } else {
      await updateCategory(editingCategoryId.value, payload)
      ElMessage.success('保存成功')
    }
    categoryDialogVisible.value = false
    await loadTree()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    categorySubmitting.value = false
  }
}

async function handleDeleteCategory(): Promise<void> {
  if (!detail.value) {
    return
  }
  const confirmed = await ElMessageBox.confirm(`确定删除分类「${detail.value.categoryName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteCategory(detail.value.id)
    ElMessage.success('删除成功')
    // 删掉的可能是当前选中节点，重新选中第一个根节点
    selectedId.value = null
    await loadTree()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

/* ------------------------------ 扩展字段 ------------------------------ */

const fieldDialogVisible = ref(false)
const fieldDialogTitle = ref('新增扩展字段')
const fieldSubmitting = ref(false)
const editingFieldId = ref<number | null>(null)
const fieldFormRef = ref<FormInstance>()

const fieldForm = reactive({
  fieldName: '',
  fieldCode: '',
  fieldType: FieldType.TEXT as number,
  isRequired: 0,
  isSearchable: 1,
  sortNo: 0,
  options: [] as string[],
  status: 1,
})

const fieldRules: FormRules = {
  fieldName: [
    { required: true, message: '请输入字段名称', trigger: 'blur' },
    { max: 128, message: '字段名称不能超过 128 个字符', trigger: 'blur' },
  ],
  fieldCode: [
    { required: true, message: '请输入字段编码', trigger: 'blur' },
    {
      pattern: /^[A-Za-z][A-Za-z0-9_]{0,63}$/,
      message: '字段编码需以字母开头，只能包含字母、数字与下划线，最长 64 个字符',
      trigger: 'blur',
    },
  ],
}

/** 下拉类型才要配选项 */
const needOptions = computed(() => fieldForm.fieldType === FieldType.SELECT)

function openCreateField(): void {
  editingFieldId.value = null
  fieldDialogTitle.value = '新增扩展字段'
  fieldForm.fieldName = ''
  fieldForm.fieldCode = ''
  fieldForm.fieldType = FieldType.TEXT
  fieldForm.isRequired = 0
  fieldForm.isSearchable = 1
  fieldForm.sortNo = 0
  fieldForm.options = []
  fieldForm.status = 1
  fieldDialogVisible.value = true
  fieldFormRef.value?.clearValidate()
}

function openEditField(row: CategoryField): void {
  editingFieldId.value = row.id
  fieldDialogTitle.value = '编辑扩展字段'
  fieldForm.fieldName = row.fieldName
  fieldForm.fieldCode = row.fieldCode
  fieldForm.fieldType = row.fieldType
  fieldForm.isRequired = row.isRequired
  fieldForm.isSearchable = row.isSearchable
  fieldForm.sortNo = row.sortNo
  fieldForm.options = [...(row.options ?? [])]
  fieldForm.status = row.status
  fieldDialogVisible.value = true
  fieldFormRef.value?.clearValidate()
}

async function submitField(): Promise<void> {
  if (!fieldFormRef.value || selectedId.value === null) {
    return
  }
  const valid = await fieldFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (needOptions.value && fieldForm.options.length === 0) {
    ElMessage.error('字段类型为下拉时必须至少配置一个选项')
    return
  }
  const payload = {
    fieldName: fieldForm.fieldName.trim(),
    fieldType: fieldForm.fieldType,
    isRequired: fieldForm.isRequired,
    isSearchable: fieldForm.isSearchable,
    sortNo: fieldForm.sortNo,
    options: needOptions.value ? fieldForm.options : [],
    status: fieldForm.status,
  }

  fieldSubmitting.value = true
  try {
    if (editingFieldId.value === null) {
      await createCategoryField(selectedId.value, { ...payload, fieldCode: fieldForm.fieldCode.trim() })
      ElMessage.success('新增成功')
    } else {
      await updateCategoryField(selectedId.value, editingFieldId.value, payload)
      ElMessage.success('保存成功')
    }
    fieldDialogVisible.value = false
    await loadDetailSections(selectedId.value)
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    fieldSubmitting.value = false
  }
}

async function toggleFieldStatus(row: CategoryField): Promise<void> {
  if (selectedId.value === null) {
    return
  }
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await updateCategoryFieldStatus(selectedId.value, row.id, nextStatus)
    ElMessage.success(nextStatus === 1 ? '启用成功' : '停用成功')
    await loadDetailSections(selectedId.value)
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleDeleteField(row: CategoryField): Promise<void> {
  if (selectedId.value === null) {
    return
  }
  const confirmed = await ElMessageBox.confirm(`确定删除字段「${row.fieldName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteCategoryField(selectedId.value, row.id)
    ElMessage.success('删除成功')
    await loadDetailSections(selectedId.value)
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

/* ------------------------------ 分类权限 ------------------------------ */

const permissionDialogVisible = ref(false)
const permissionSubmitting = ref(false)
const subjectOptions = ref<PermissionSubject[]>([])
const subjectLoading = ref(false)

const permissionForm = reactive({
  subjectType: PermissionSubjectType.DEPT as number,
  subjectId: null as number | null,
  actions: PERMISSION_ACTIONS.map((action) => action.defaultValue) as number[],
})

const subjectPlaceholder = computed(
  () => `请选择${subjectTypeLabel(permissionForm.subjectType)}`,
)

function openPermissionDialog(): void {
  permissionForm.subjectType = PermissionSubjectType.DEPT
  permissionForm.subjectId = null
  permissionForm.actions = PERMISSION_ACTIONS.map((action) => action.defaultValue)
  permissionDialogVisible.value = true
  void loadSubjects()
}

async function loadSubjects(keyword?: string): Promise<void> {
  subjectLoading.value = true
  try {
    subjectOptions.value = await listPermissionSubjects(permissionForm.subjectType, keyword)
  } catch {
    subjectOptions.value = []
  } finally {
    subjectLoading.value = false
  }
}

function handleSubjectTypeChange(): void {
  permissionForm.subjectId = null
  void loadSubjects()
}

/** 只有用户类型需要远程搜索（用户量大） */
function searchSubjects(keyword: string): void {
  if (permissionForm.subjectType !== PermissionSubjectType.USER) {
    return
  }
  void loadSubjects(keyword)
}

async function submitPermission(): Promise<void> {
  if (selectedId.value === null) {
    return
  }
  if (permissionForm.subjectId === null) {
    ElMessage.error(`请选择${subjectTypeLabel(permissionForm.subjectType)}`)
    return
  }
  const payload = {
    subjectType: permissionForm.subjectType,
    subjectId: permissionForm.subjectId,
  } as PermissionRulePayload
  PERMISSION_ACTIONS.forEach((action, index) => {
    payload[action.key] = permissionForm.actions[index]
  })

  permissionSubmitting.value = true
  try {
    await createCategoryPermission(selectedId.value, payload)
    ElMessage.success('添加成功')
    permissionDialogVisible.value = false
    await loadDetailSections(selectedId.value)
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    permissionSubmitting.value = false
  }
}

async function handleDeletePermission(row: PermissionRule): Promise<void> {
  if (selectedId.value === null) {
    return
  }
  const confirmed = await ElMessageBox.confirm(
    `确定删除「${subjectTypeLabel(row.subjectType)}：${row.subjectName ?? '-'}」的权限规则？`,
    '系统提示',
    { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' },
  ).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteCategoryPermission(selectedId.value, row.id)
    ElMessage.success('删除成功')
    await loadDetailSections(selectedId.value)
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

/** 权限表格里动作列的取值：1/0 转成是/否 */
function actionValue(row: PermissionRule, key: string): number {
  return (row as unknown as Record<string, number>)[key]
}
</script>

<template>
  <div class="category-page">
    <el-card class="category-page__tree" shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-header__title">分类树</span>
          <div class="card-header__actions">
            <el-button v-permission="'doc:category:add'" type="primary" size="small" @click="openCreateRoot">
              新增分类
            </el-button>
          </div>
        </div>
      </template>

      <el-tree
        ref="treeRef"
        v-loading="treeLoading"
        :data="categoryTree"
        node-key="id"
        default-expand-all
        highlight-current
        :expand-on-click-node="false"
        @node-click="handleNodeClick"
      >
        <template #default="{ data }">
          <span class="tree-node" :class="{ 'node-disabled': data.status === 0 }">
            <span>{{ data.categoryName }}</span>
            <span class="tree-node__code">{{ data.categoryCode }}</span>
          </span>
        </template>
      </el-tree>
    </el-card>

    <el-card class="category-page__detail" shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-header__title">
            {{ detail ? `${detail.categoryName}(ID: ${detail.id})` : '分类详情' }}
          </span>
          <div v-if="detail" class="card-header__actions">
            <el-button v-permission="'doc:category:add'" size="small" @click="openCreateChild">新增子类</el-button>
            <el-button v-permission="'doc:category:bindVersionRule'" size="small" type="warning"
                       @click="openPermissionDialog">
              添加权限
            </el-button>
            <el-button v-permission="'doc:category:edit'" size="small" type="primary" @click="openEditCategory">
              编辑
            </el-button>
            <el-button v-permission="'doc:category:fieldConfig'" size="small" type="primary"
                       @click="openCreateField">
              新增自定义字段
            </el-button>
            <el-button v-permission="'doc:category:delete'" size="small" type="danger" @click="handleDeleteCategory">
              删除
            </el-button>
          </div>
        </div>
      </template>

      <template v-if="detail">
        <el-descriptions v-loading="detailLoading" :column="2" border>
          <el-descriptions-item label="分类编码">{{ detail.categoryCode }}</el-descriptions-item>
          <el-descriptions-item label="版本规则">{{ detail.versionRuleName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusLabel(detail.status) }}</el-descriptions-item>
          <el-descriptions-item label="排序">{{ detail.sortNo }}</el-descriptions-item>
        </el-descriptions>

        <div class="section">
          <div class="section__title">
            <strong>扩展字段</strong>
            <span class="section__note">继承字段只读，本级字段可维护。</span>
          </div>
          <el-table scrollbar-always-on :data="fields" border>
            <el-table-column prop="fieldName" label="字段名称" min-width="140" />
            <el-table-column prop="fieldCode" label="字段编码" min-width="140" />
            <el-table-column label="来源分类" min-width="140">
              <template #default="{ row }">
                <el-tag v-if="!row.inherited" type="success" size="small">本级字段</el-tag>
                <span v-else>继承自：{{ row.ownerCategoryName }}</span>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="90">
              <template #default="{ row }">{{ fieldTypeLabel(row.fieldType) }}</template>
            </el-table-column>
            <el-table-column label="必填" width="80">
              <template #default="{ row }">{{ yesNoLabel(row.isRequired) }}</template>
            </el-table-column>
            <el-table-column label="可搜索" width="90">
              <template #default="{ row }">{{ yesNoLabel(row.isSearchable) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">{{ statusLabel(row.status) }}</template>
            </el-table-column>
            <el-table-column prop="sortNo" label="排序" width="80" />
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <template v-if="!row.inherited">
                  <el-button v-permission="'doc:category:fieldConfig'" link type="primary"
                             @click="openEditField(row)">
                    编辑
                  </el-button>
                  <el-button v-permission="'doc:category:fieldConfig'" link type="warning"
                             @click="toggleFieldStatus(row)">
                    {{ row.status === 1 ? '停用' : '启用' }}
                  </el-button>
                  <el-button v-permission="'doc:category:fieldConfig'" link type="danger"
                             @click="handleDeleteField(row)">
                    删除
                  </el-button>
                </template>
                <span v-else class="readonly-text">只读</span>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="section">
          <div class="section__title">
            <strong>当前权限</strong>
            <span class="section__note">配置该分类下文档的权限。</span>
          </div>
          <el-table scrollbar-always-on :data="rules" border empty-text="暂无权限规则，点击上方「添加权限」按钮配置">
            <el-table-column label="主体类型" width="100">
              <template #default="{ row }">{{ subjectTypeLabel(row.subjectType) }}</template>
            </el-table-column>
            <el-table-column label="主体" min-width="160">
              <template #default="{ row }">
                {{ row.subjectName ?? '-' }}<span v-if="row.subjectCode" class="subject-code">{{ row.subjectCode }}</span>
              </template>
            </el-table-column>
            <el-table-column v-for="action in PERMISSION_ACTIONS" :key="action.key" :label="action.label" width="96">
              <template #default="{ row }">{{ yesNoLabel(actionValue(row, action.key)) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button v-permission="'doc:category:bindVersionRule'" link type="danger"
                           @click="handleDeletePermission(row)">
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </template>
      <el-empty v-else description="请选择左侧分类" />
    </el-card>

    <!-- 新增 / 编辑分类 -->
    <el-dialog v-model="categoryDialogVisible" :title="categoryDialogTitle" width="520px" append-to-body>
      <el-form ref="categoryFormRef" :model="categoryForm" :rules="categoryRules" label-width="88px">
        <el-form-item label="上级ID">
          <el-input :model-value="categoryForm.parentId" disabled />
        </el-form-item>
        <el-form-item label="上级名称">
          <el-input :model-value="categoryForm.parentName" disabled />
        </el-form-item>
        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="categoryForm.categoryName" maxlength="128" />
        </el-form-item>
        <el-form-item label="分类编码" prop="categoryCode">
          <el-input v-model="categoryForm.categoryCode" maxlength="64" />
        </el-form-item>
        <el-form-item label="版本规则">
          <el-select v-model="categoryForm.versionRuleId" clearable placeholder="请选择版本规则" class="full-width">
            <el-option
              v-for="rule in versionRuleOptions"
              :key="rule.id"
              :label="rule.ruleName"
              :value="rule.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="categoryForm.sortNo" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="categoryForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="categoryDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="categorySubmitting" @click="submitCategory">确定</el-button>
      </template>
    </el-dialog>

    <!-- 新增权限规则 -->
    <el-dialog v-model="permissionDialogVisible" title="新增权限规则" width="560px" append-to-body>
      <el-form label-width="88px">
        <el-form-item label="当前分类">
          <span>{{ detail?.categoryName }} (ID: {{ detail?.id }})</span>
        </el-form-item>
        <el-form-item label="目标类型">
          <el-input model-value="分类（自动绑定）" disabled />
        </el-form-item>
        <el-form-item label="目标主体">
          <el-input :model-value="detail?.categoryName ?? ''" disabled />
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
            :placeholder="subjectPlaceholder"
            class="full-width"
            :remote="permissionForm.subjectType === PermissionSubjectType.USER"
            :remote-method="searchSubjects"
            :loading="subjectLoading"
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

    <!-- 新增 / 编辑扩展字段 -->
    <el-dialog v-model="fieldDialogVisible" :title="fieldDialogTitle" width="520px" append-to-body>
      <el-form ref="fieldFormRef" :model="fieldForm" :rules="fieldRules" label-width="88px">
        <el-form-item label="所属分类">
          <el-input :model-value="detail?.categoryName ?? ''" disabled />
        </el-form-item>
        <el-form-item label="字段名称" prop="fieldName">
          <el-input v-model="fieldForm.fieldName" maxlength="128" placeholder="如 供应商名称" />
        </el-form-item>
        <el-form-item label="字段编码" prop="fieldCode">
          <el-input
            v-model="fieldForm.fieldCode"
            maxlength="64"
            placeholder="如 supplierName"
            :disabled="editingFieldId !== null"
          />
        </el-form-item>
        <el-form-item label="字段类型">
          <el-select v-model="fieldForm.fieldType" class="full-width" placeholder="选择字段类型">
            <el-option
              v-for="item in FIELD_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="needOptions" label="下拉选项">
          <el-select
            v-model="fieldForm.options"
            multiple
            filterable
            allow-create
            default-first-option
            placeholder="输入选项后回车添加"
            class="full-width"
          />
        </el-form-item>
        <el-form-item label="必填">
          <el-switch v-model="fieldForm.isRequired" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="可搜索">
          <el-switch v-model="fieldForm.isSearchable" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="fieldForm.sortNo" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="fieldForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="fieldDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="fieldSubmitting" @click="submitField">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.category-page {
  display: flex;
  gap: 16px;
  align-items: stretch;
  min-height: 0;
}

.category-page__tree {
  display: flex;
  max-height: calc(100vh - 174px);
  flex: 0 0 300px;
  flex-direction: column;
  min-height: 0;
}

.category-page__detail {
  display: flex;
  max-height: calc(100vh - 174px);
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.category-page__tree :deep(.el-card__body),
.category-page__detail :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  overflow: auto;
  overscroll-behavior: contain;
}

@media (max-width: 1180px) {
  .category-page {
    display: block;
    height: auto;
  }

  .category-page__tree {
    max-height: 320px;
    margin-bottom: 12px;
  }

  .category-page__detail {
    min-height: 420px;
  }
}

.card-header {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
}

.card-header__title {
  font-size: 15px;
  font-weight: 600;
}

.card-header__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tree-node {
  display: flex;
  align-items: center;
  gap: 8px;
}

.tree-node__code {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.node-disabled {
  color: var(--el-text-color-disabled);
}

.section {
  margin-top: 20px;
}

.section__title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.section__note {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.readonly-text {
  color: var(--el-text-color-secondary);
}

.subject-code {
  margin-left: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.full-width {
  width: 100%;
}
</style>
