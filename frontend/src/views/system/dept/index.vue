<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import {
  createDept,
  deleteDept,
  getDept,
  getDeptTree,
  updateDept,
  updateDeptStatus,
} from '@/api/system'
import { pageUsers } from '@/api/system'
import { statusLabel } from '@/constants/system'
import type { DeptDetail, DeptNode } from '@/types/system'

/**
 * 部门管理（需求 M03-009 ~ M03-012）。
 *
 * 页面结构：
 *   - 左侧「部门树」卡片：新增部门、刷新两个按钮 + 部门树；
 *   - 右侧信息区：部门编码、上级部门、负责人、排序、状态、更新时间、备注，
 *     底部四个操作：新增下级、编辑、停用/启用、删除；
 *   - 新增/编辑是抽屉：上级部门、部门名称（必填）、部门编码、负责人、排序、状态、备注。
 *
 * 两条服务端口径在这里体现：
 *   - 停用不级联（下级与用户归属不受影响），因此界面上只灰化显示，不做二次确认之外的处理；
 *   - 删除要满足"无下级、无用户、无文档归属、无角色部门范围引用"，被引用时后端会返回具体原因。
 */
defineOptions({ name: 'SystemDeptIndex' })

const treeLoading = ref(false)
const deptTree = ref<DeptNode[]>([])
const treeRef = ref()
const selectedId = ref<number | null>(null)
const detail = ref<DeptDetail | null>(null)
const detailLoading = ref(false)

/** 负责人下拉：用户较多，用远程搜索按姓名/账号查，避免一次拉全量 */
const leaderOptions = ref<Array<{ id: number; realName: string; username: string }>>([])
const leaderLoading = ref(false)

onMounted(loadTree)

async function loadTree(keepSelection = true): Promise<void> {
  treeLoading.value = true
  try {
    deptTree.value = await getDeptTree()
    if (keepSelection && selectedId.value !== null) {
      // 刷新后尽量停留在原节点，节点被删则回退到第一个根节点
      const stillExists = findNode(deptTree.value, selectedId.value)
      if (stillExists) {
        await selectDept(stillExists)
        return
      }
    }
    const first = deptTree.value[0]
    if (first) {
      await selectDept(first)
    } else {
      selectedId.value = null
      detail.value = null
    }
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    treeLoading.value = false
  }
}

function findNode(nodes: DeptNode[], id: number): DeptNode | null {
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

async function selectDept(node: DeptNode): Promise<void> {
  selectedId.value = node.id
  treeRef.value?.setCurrentKey(node.id)
  detailLoading.value = true
  try {
    detail.value = await getDept(node.id)
  } catch {
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增部门')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  parentId: null as number | null,
  deptName: '',
  deptCode: '',
  leaderUserId: null as number | null,
  sortNo: 0,
  status: 1,
  remark: '',
})

/** 与后端 DTO 同一套规则：只有部门名称必填，长度分别对应列宽 */
const rules: FormRules = {
  deptName: [
    { required: true, message: '请输入部门名称', trigger: 'blur' },
    { max: 128, message: '部门名称长度不能超过 128 个字符', trigger: 'blur' },
  ],
  deptCode: [{ max: 64, message: '部门编码长度不能超过 64 个字符', trigger: 'blur' }],
}

/** 上级部门下拉：扁平展示全部部门（使用下拉选择） */
const deptFlatOptions = computed(() => {
  const flat: Array<{ id: number; label: string; depth: number }> = []
  const walk = (nodes: DeptNode[], depth: number): void => {
    for (const node of nodes) {
      flat.push({ id: node.id, label: node.deptName, depth })
      if (node.children?.length) {
        walk(node.children, depth + 1)
      }
    }
  }
  walk(deptTree.value, 0)
  return flat
})

/** 新增顶级部门（「新增部门」按钮） */
function openCreateTop(): void {
  openCreate(null, '新增部门')
}

/** 新增下级（系统右侧信息区的「新增下级」按钮） */
function openCreateChild(): void {
  if (selectedId.value === null) {
    return
  }
  openCreate(selectedId.value, '新增下级部门')
}

function openCreate(parentId: number | null, title: string): void {
  editingId.value = null
  drawerTitle.value = title
  form.parentId = parentId
  form.deptName = ''
  form.deptCode = ''
  form.leaderUserId = null
  form.sortNo = 0
  form.status = 1
  form.remark = ''
  drawerVisible.value = true
  leaderOptions.value = []
  formRef.value?.clearValidate()
}

async function openEdit(): Promise<void> {
  if (!detail.value) {
    return
  }
  editingId.value = detail.value.id
  drawerTitle.value = '编辑部门'
  form.parentId = detail.value.parentId === 0 ? null : detail.value.parentId
  form.deptName = detail.value.deptName
  form.deptCode = detail.value.deptCode ?? ''
  form.leaderUserId = detail.value.leaderUserId
  form.sortNo = detail.value.sortNo
  form.status = detail.value.status
  form.remark = detail.value.remark ?? ''
  drawerVisible.value = true
  formRef.value?.clearValidate()
  if (detail.value.leaderUserId !== null) {
    leaderOptions.value = [
      {
        id: detail.value.leaderUserId,
        realName: detail.value.leaderName ?? '当前负责人',
        username: '',
      },
    ]
  }
}

async function searchLeaders(keyword: string): Promise<void> {
  leaderLoading.value = true
  try {
    const result = await pageUsers({ pageNum: 1, pageSize: 50, realName: keyword || undefined })
    leaderOptions.value = result.records.map((user) => ({
      id: user.id,
      realName: user.realName,
      username: user.username,
    }))
  } catch {
    leaderOptions.value = []
  } finally {
    leaderLoading.value = false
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
  const payload = {
    parentId: form.parentId,
    deptName: form.deptName.trim(),
    deptCode: form.deptCode.trim(),
    leaderUserId: form.leaderUserId,
    sortNo: form.sortNo,
    status: form.status,
    remark: form.remark.trim(),
  }

  submitting.value = true
  try {
    if (editingId.value === null) {
      await createDept(payload)
      ElMessage.success('新增成功')
    } else {
      await updateDept(editingId.value, payload)
      ElMessage.success('保存成功')
    }
    drawerVisible.value = false
    await loadTree()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

/* ------------------------- 启停 / 删除 ------------------------- */

async function handleToggleStatus(): Promise<void> {
  if (!detail.value) {
    return
  }
  const nextStatus = detail.value.status === 1 ? 0 : 1
  try {
    await updateDeptStatus(detail.value.id, { status: nextStatus })
    ElMessage.success(nextStatus === 1 ? '启用成功' : '停用成功')
    await loadTree()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleDelete(): Promise<void> {
  if (!detail.value) {
    return
  }
  const confirmed = await ElMessageBox.confirm(`确定删除部门「${detail.value.deptName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteDept(detail.value.id)
    ElMessage.success('删除成功')
    // 删掉的可能是当前选中节点，重新选中第一个根节点
    selectedId.value = null
    await loadTree()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}
</script>

<template>
  <div class="dept-page">
    <el-card class="dept-page__tree" shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-header__title">部门树</span>
          <div class="card-header__actions">
            <el-button v-permission="'system:dept:add'" type="primary" size="small" @click="openCreateTop">
              新增部门
            </el-button>
            <el-button size="small" @click="loadTree()">刷新</el-button>
          </div>
        </div>
      </template>

      <el-tree
        ref="treeRef"
        v-loading="treeLoading"
        :data="deptTree"
        node-key="id"
        default-expand-all
        highlight-current
        :expand-on-click-node="false"
        @node-click="selectDept"
      >
        <template #default="{ data }">
          <span :class="{ 'node-disabled': data.status === 0 }">{{ data.deptName }}</span>
        </template>
      </el-tree>
    </el-card>

    <el-card class="dept-page__detail" shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-header__title">{{ detail?.deptName ?? '部门信息' }}</span>
          <div v-if="detail" class="card-header__actions">
            <el-button v-permission="'system:dept:add'" size="small" @click="openCreateChild">新增下级</el-button>
            <el-button v-permission="'system:dept:edit'" size="small" @click="openEdit">编辑</el-button>
            <el-button v-permission="'system:dept:updateStatus'" size="small" @click="handleToggleStatus">
              {{ detail.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button v-permission="'system:dept:delete'" size="small" type="danger" @click="handleDelete">
              删除
            </el-button>
          </div>
        </div>
      </template>

      <el-descriptions v-if="detail" v-loading="detailLoading" :column="2" border>
        <el-descriptions-item label="部门编码">{{ detail.deptCode || '-' }}</el-descriptions-item>
        <!-- 顶级部门的 parentId 是 0、parentName 为空：与同排其它字段一样显示 '-'，不显示裸的 0 -->
        <el-descriptions-item label="上级部门">{{ detail.parentName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="负责人">{{ detail.leaderName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="排序">{{ detail.sortNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusLabel(detail.status) }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ detail.updatedAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-empty v-else description="请选择左侧部门" />
    </el-card>

    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="上级部门">
          <el-select v-model="form.parentId" placeholder="顶级部门" clearable class="full-width">
            <el-option v-for="item in deptFlatOptions" :key="item.id" :label="item.label" :value="item.id">
              <span :style="{ marginInlineStart: `${item.depth * 1.25}em` }">{{ item.label }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" maxlength="128" />
        </el-form-item>
        <el-form-item label="部门编码" prop="deptCode">
          <el-input v-model="form.deptCode" maxlength="64" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-select
            v-model="form.leaderUserId"
            filterable
            remote
            clearable
            placeholder="输入姓名搜索"
            class="full-width"
            :remote-method="searchLeaders"
            :loading="leaderLoading"
          >
            <el-option
              v-for="user in leaderOptions"
              :key="user.id"
              :label="user.username ? `${user.realName} / ${user.username}` : user.realName"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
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
.dept-page {
  display: flex;
  gap: 16px;
  align-items: stretch;
  min-height: 0;
}

.dept-page__tree {
  display: flex;
  max-height: calc(100vh - 174px);
  flex: 0 0 280px;
  flex-direction: column;
  min-height: 0;
}

.dept-page__detail {
  display: flex;
  max-height: calc(100vh - 174px);
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.dept-page__tree :deep(.el-card__body),
.dept-page__detail :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  overflow: auto;
  overscroll-behavior: contain;
}

@media (max-width: 1180px) {
  .dept-page {
    display: block;
    height: auto;
  }

  .dept-page__tree {
    max-height: 320px;
    margin-bottom: 12px;
  }

  .dept-page__detail {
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

.node-disabled {
  color: var(--el-text-color-disabled);
}

.full-width {
  width: 100%;
}
</style>
