<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import {
  createPermissionRule,
  deletePermissionRule,
  listPermissionSubjects,
  listPermissionTargets,
  pagePermissionRules,
  updatePermissionRule,
} from '@/api/document'
import {
  PERMISSION_ACTIONS,
  PermissionSubjectType,
  SUBJECT_TYPE_OPTIONS,
  TARGET_TYPE_OPTIONS,
  PermissionTargetType,
  subjectTypeLabel,
  targetTypeLabel,
  yesNoLabel,
} from '@/constants/document'
import type {
  PermissionRule,
  PermissionRulePayload,
  PermissionSubject,
  PermissionTarget,
} from '@/types/document-config'
import PermissionActionList from '@/components/PermissionActionList.vue'

/**
 * 权限规则（需求 M06-003 ~ M06-006：集中维护与集中授权）。
 *
 * 结构与交互对照线上 /permissionRule：
 *   - 筛选：目标类型 + 目标（分类或文档）+ 查询 / 重置；
 *   - 顶部：新增规则；
 *   - 列表列：目标类型、目标、主体类型、主体、查看、下载、上传版本、编辑元数据、发布、可审核、
 *     作废/归档（+ 操作）；
 *   - 行操作：编辑、删除；
 *   - 新增/编辑是抽屉：目标类型、目标选择、主体类型、主体选择、权限动作（七个开关，带说明文案）。
 *
 * 与分类管理页的「添加权限」共用同一套服务端校验：同一目标 + 同一主体只能有一条规则。
 * 规则改完立即生效——权限判定每次请求都按库里的规则算，不做缓存，也不需要让用户重新登录。
 */
defineOptions({ name: 'DocPermissionRuleIndex' })

const loading = ref(false)
const tableData = ref<PermissionRule[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  targetType: null as number | null,
  targetId: null as number | null,
})

const filterTargets = ref<PermissionTarget[]>([])
const filterTargetLoading = ref(false)

onMounted(() => {
  void loadRules()
})

async function loadRules(): Promise<void> {
  loading.value = true
  try {
    const result = await pagePermissionRules({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      targetType: query.targetType,
      targetId: query.targetId,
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
  void loadRules()
}

function handleReset(): void {
  query.targetType = null
  query.targetId = null
  filterTargets.value = []
  handleSearch()
}

/** 筛选里的目标类型一变就换目标下拉的候选项，并清掉已选的值 */
function handleFilterTargetTypeChange(): void {
  query.targetId = null
  void loadFilterTargets()
}

async function loadFilterTargets(keyword?: string): Promise<void> {
  if (query.targetType === null) {
    filterTargets.value = []
    return
  }
  filterTargetLoading.value = true
  try {
    filterTargets.value = await listPermissionTargets(query.targetType, keyword)
  } catch {
    filterTargets.value = []
  } finally {
    filterTargetLoading.value = false
  }
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增权限规则')
const submitting = ref(false)
const editingId = ref<number | null>(null)

const form = reactive({
  targetType: PermissionTargetType.CATEGORY as number,
  targetId: null as number | null,
  subjectType: PermissionSubjectType.DEPT as number,
  subjectId: null as number | null,
  actions: PERMISSION_ACTIONS.map((action) => action.defaultValue) as number[],
})

const targetOptions = ref<PermissionTarget[]>([])
const targetLoading = ref(false)
const subjectOptions = ref<PermissionSubject[]>([])
const subjectLoading = ref(false)

const targetPlaceholder = () => `请选择${targetTypeLabel(form.targetType)}`
const subjectPlaceholder = () => `请选择${subjectTypeLabel(form.subjectType)}`

function openCreate(): void {
  editingId.value = null
  drawerTitle.value = '新增权限规则'
  form.targetType = PermissionTargetType.CATEGORY
  form.targetId = null
  form.subjectType = PermissionSubjectType.DEPT
  form.subjectId = null
  form.actions = PERMISSION_ACTIONS.map((action) => action.defaultValue)
  drawerVisible.value = true
  void loadTargetOptions()
  void loadSubjectOptions()
}

function openEdit(row: PermissionRule): void {
  editingId.value = row.id
  drawerTitle.value = '编辑权限规则'
  form.targetType = row.targetType
  form.targetId = row.targetId
  form.subjectType = row.subjectType
  form.subjectId = row.subjectId
  form.actions = PERMISSION_ACTIONS.map((action) =>
    (row as unknown as Record<string, number>)[action.key] ?? 0,
  )
  drawerVisible.value = true
  void loadTargetOptions()
  void loadSubjectOptions()
}

function handleTargetTypeChange(): void {
  form.targetId = null
  void loadTargetOptions()
}

function handleSubjectTypeChange(): void {
  form.subjectId = null
  void loadSubjectOptions()
}

async function loadTargetOptions(keyword?: string): Promise<void> {
  targetLoading.value = true
  try {
    targetOptions.value = await listPermissionTargets(form.targetType, keyword)
  } catch {
    targetOptions.value = []
  } finally {
    targetLoading.value = false
  }
}

async function loadSubjectOptions(keyword?: string): Promise<void> {
  subjectLoading.value = true
  try {
    subjectOptions.value = await listPermissionSubjects(form.subjectType, keyword)
  } catch {
    subjectOptions.value = []
  } finally {
    subjectLoading.value = false
  }
}

async function handleSubmit(): Promise<void> {
  if (form.targetId === null) {
    ElMessage.error(targetPlaceholder())
    return
  }
  if (form.subjectId === null) {
    ElMessage.error(subjectPlaceholder())
    return
  }
  const payload: PermissionRulePayload = {
    targetType: form.targetType,
    targetId: form.targetId,
    subjectType: form.subjectType,
    subjectId: form.subjectId,
  }
  PERMISSION_ACTIONS.forEach((action, index) => {
    payload[action.key] = form.actions[index]
  })

  submitting.value = true
  try {
    if (editingId.value === null) {
      await createPermissionRule(payload)
      ElMessage.success('新增成功')
    } else {
      await updatePermissionRule(editingId.value, payload)
      ElMessage.success('保存成功')
    }
    drawerVisible.value = false
    await loadRules()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: PermissionRule): Promise<void> {
  const target = row.targetName ?? '-'
  const subject = row.subjectName ?? '-'
  const confirmed = await ElMessageBox.confirm(
    `确定删除「${targetTypeLabel(row.targetType)}：${target}」上「${subjectTypeLabel(row.subjectType)}：${subject}」的权限规则？`,
    '系统提示',
    { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' },
  ).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deletePermissionRule(row.id)
    ElMessage.success('删除成功')
    await loadRules()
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
  <div class="permission-page">
    <el-card shadow="never">
      <div class="filter-bar">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="目标类型">
            <el-select
              v-model="query.targetType"
              placeholder="目标类型"
              clearable
              style="width: 140px"
              @change="handleFilterTargetTypeChange"
            >
              <el-option
                v-for="item in TARGET_TYPE_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="目标">
            <el-select
              v-model="query.targetId"
              filterable
              remote
              clearable
              :disabled="query.targetType === null"
              :placeholder="query.targetType === null ? '请先选择目标类型' : `请选择${targetTypeLabel(query.targetType)}`"
              :remote-method="loadFilterTargets"
              :loading="filterTargetLoading"
              style="width: 220px"
            >
              <el-option
                v-for="item in filterTargets"
                :key="item.id"
                :label="item.code ? `${item.name}（${item.code}）` : item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
        <el-button v-permission="'doc:permission:add'" type="primary" @click="openCreate">新增规则</el-button>
      </div>
    </el-card>

    <el-card class="permission-page__table" shadow="never">
      <el-table v-loading="loading" :data="tableData" border>
        <el-table-column label="目标类型" width="100">
          <template #default="{ row }">{{ targetTypeLabel(row.targetType) }}</template>
        </el-table-column>
        <el-table-column label="目标" min-width="200">
          <template #default="{ row }">
            {{ row.targetName ?? '-' }}
            <span v-if="row.targetCode" class="sub-text">{{ row.targetCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="主体类型" width="100">
          <template #default="{ row }">{{ subjectTypeLabel(row.subjectType) }}</template>
        </el-table-column>
        <el-table-column label="主体" min-width="160">
          <template #default="{ row }">
            {{ row.subjectName ?? '-' }}
            <span v-if="row.subjectCode" class="sub-text">{{ row.subjectCode }}</span>
          </template>
        </el-table-column>
        <el-table-column v-for="action in PERMISSION_ACTIONS" :key="action.key" :label="action.label" width="96">
          <template #default="{ row }">{{ yesNoLabel(actionValue(row, action.key)) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'doc:permission:edit'" link type="primary" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button v-permission="'doc:permission:delete'" link type="danger" @click="handleDelete(row)">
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
        @current-change="loadRules"
        @size-change="handleSearch"
      />
    </el-card>

    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="520px">
      <el-form label-width="88px">
        <el-form-item label="目标类型">
          <el-select v-model="form.targetType" class="full-width" @change="handleTargetTypeChange">
            <el-option
              v-for="item in TARGET_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="目标选择">
          <el-select
            v-model="form.targetId"
            filterable
            remote
            clearable
            :placeholder="targetPlaceholder()"
            :remote-method="loadTargetOptions"
            :loading="targetLoading"
            class="full-width"
          >
            <el-option
              v-for="item in targetOptions"
              :key="item.id"
              :label="item.code ? `${item.name}（${item.code}）` : item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="主体类型">
          <el-select v-model="form.subjectType" class="full-width" @change="handleSubjectTypeChange">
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
            v-model="form.subjectId"
            filterable
            remote
            clearable
            :placeholder="subjectPlaceholder()"
            :remote-method="loadSubjectOptions"
            :loading="subjectLoading"
            class="full-width"
          >
            <el-option
              v-for="item in subjectOptions"
              :key="item.id"
              :label="item.code ? `${item.name}（${item.code}）` : item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="权限动作">
          <PermissionActionList v-model="form.actions" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.permission-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.filter-bar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

/* 筛选项换行时留出行间距：inline 表单项本身只靠 margin-bottom 撑行距，改成 flex + row-gap
   后最后一行不会多出空档，查询/重置也不会顶在上一行控件下面（窗口窄时会出现换行） */
.filter-bar :deep(.el-form) {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  row-gap: 12px;
}

.filter-bar :deep(.el-form-item) {
  margin-bottom: 0;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.sub-text {
  margin-left: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.full-width {
  width: 100%;
}
</style>
