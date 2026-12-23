<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules, type UploadFile } from 'element-plus'

import {
  assignUserRoles,
  createUser,
  deleteUser,
  getDeptTree,
  getRoleOptions,
  getUser,
  importUsers,
  pageUsers,
  resetUserPassword,
  updateUser,
  updateUserStatus,
} from '@/api/system'
import FilterLayout from '@/components/FilterLayout.vue'
import { STATUS_OPTIONS, statusLabel } from '@/constants/system'
import { useUserStore } from '@/stores/user'
import type { DeptNode, RoleOption, UserImportResult, UserRow } from '@/types/system'

/**
 * 用户管理（需求 M03-001 ~ M03-008）。
 *
 * 页面结构：
 *   - 顶部两个入口：新增用户、用户导入（导入直接选表格文件，没有中间弹窗）；
 *   - 筛选：登录账号、真实姓名、部门、状态 + 查询 / 重置；
 *   - 列表列：登录账号、真实姓名、手机号、邮箱、部门、岗位/职务、状态、最后登录、创建时间；
 *   - 行操作：角色、编辑、停用/启用、重置密码、删除；
 *   - 新增/编辑是抽屉，字段：登录账号（仅新增可填）、真实姓名、手机号、邮箱、部门、岗位/职务、角色、状态、备注。
 *
 * 两处交互的"不弹确认"行为：停用/启用点击即生效（如此）；
 * 重置密码与删除则要二次确认，文案保持一致（「确定将用户「X」的密码重置为默认密码？」/「确定删除用户「X」？」）。
 *
 * 权限：按钮用 v-permission 按权限标识显隐，服务端还会再校验一次。
 */
defineOptions({ name: 'SystemUserIndex' })

const loading = ref(false)
const userStore = useUserStore()
const canManageUsers = computed(() => userStore.userInfo?.admin === true)
const tableData = ref<UserRow[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  username: '',
  realName: '',
  deptId: null as number | null,
  status: null as number | null,
})
const deptOptions = ref<Array<{ id: number; deptName: string }>>([])
const deptTree = ref<DeptNode[]>([])
const deptTreeRef = ref()
const selectedDeptId = ref<number | null>(null)
const userTableRef = ref()
const deptKeyword = ref('')
const roleOptions = ref<RoleOption[]>([])

/* ------------------------------- 列表 ------------------------------- */

onMounted(async () => {
  const tasks = [loadUsers(), loadDeptOptions()]
  if (canManageUsers.value) {
    tasks.push(loadRoleOptions())
  }
  await Promise.all(tasks)
})

async function loadUsers(resetTableScroll = false): Promise<void> {
  loading.value = true
  try {
    const result = await pageUsers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      username: query.username.trim() || undefined,
      realName: query.realName.trim() || undefined,
      deptId: query.deptId,
      status: query.status,
    })
    tableData.value = result.records
    total.value = result.total
    if (resetTableScroll) {
      await nextTick()
      userTableRef.value?.setScrollLeft(0)
    }
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function handleSearch(): void {
  query.pageNum = 1
  loadUsers(true)
}

function handleReset(): void {
  query.username = ''
  query.realName = ''
  query.status = null
  handleSearch()
}

/** 部门树同时供左侧导航与用户新增/编辑表单复用 */
async function loadDeptOptions(): Promise<void> {
  try {
    const tree = await getDeptTree()
    deptTree.value = tree
    const flat: Array<{ id: number; deptName: string }> = []
    const walk = (nodes: DeptNode[]): void => {
      for (const node of nodes) {
        flat.push({ id: node.id, deptName: node.deptName })
        if (node.children?.length) {
          walk(node.children)
        }
      }
    }
    walk(tree)
    deptOptions.value = flat
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

function filterDeptNode(keyword: string, data: DeptNode): boolean {
  return !keyword || data.deptName.toLowerCase().includes(keyword.toLowerCase())
}

function handleDeptSelect(dept: DeptNode | null): void {
  selectedDeptId.value = dept?.id ?? null
  // 顶级公司节点代表全公司范围，与「全部用户」保持一致。
  query.deptId = dept && dept.parentId !== 0 ? dept.id : null
  if (!dept) {
    deptTreeRef.value?.setCurrentKey(null)
  }
  handleSearch()
}

function handleDeptSearch(): void {
  deptTreeRef.value?.filter(deptKeyword.value)
}

/** 角色下拉只给启用角色，与后端「停用角色不能分配」的校验一致 */
async function loadRoleOptions(): Promise<void> {
  try {
    roleOptions.value = await getRoleOptions()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增用户')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  username: '',
  realName: '',
  mobile: '',
  email: '',
  deptId: null as number | null,
  jobTitle: '',
  roleIds: [] as number[],
  status: 1,
  remark: '',
})

/** 校验口径与后端 DTO 一致：必填、长度、手机号与邮箱格式 */
const rules: FormRules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { min: 2, max: 64, message: '登录账号长度需为 2-64 个字符', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_.-]+$/,
      message: '登录账号只能包含字母、数字、下划线、点和中划线',
      trigger: 'blur',
    },
  ],
  realName: [
    { required: true, message: '请输入姓名', trigger: 'blur' },
    { max: 64, message: '姓名长度不能超过 64 个字符', trigger: 'blur' },
  ],
  mobile: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
}

function openCreate(): void {
  editingId.value = null
  drawerTitle.value = '新增用户'
  form.username = ''
  form.realName = ''
  form.mobile = ''
  form.email = ''
  form.deptId = null
  form.jobTitle = ''
  form.roleIds = []
  form.status = 1
  form.remark = ''
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

async function openEdit(row: UserRow): Promise<void> {
  editingId.value = row.id
  drawerTitle.value = '编辑用户'
  drawerVisible.value = true
  formRef.value?.clearValidate()
  try {
    const detail = await getUser(row.id)
    form.username = detail.username
    form.realName = detail.realName ?? ''
    form.mobile = detail.mobile ?? ''
    form.email = detail.email ?? ''
    form.deptId = detail.deptId
    form.jobTitle = detail.jobTitle ?? ''
    form.roleIds = detail.roleIds ?? []
    form.status = detail.status
    form.remark = detail.remark ?? ''
  } catch {
    drawerVisible.value = false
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
    realName: form.realName.trim(),
    mobile: form.mobile.trim(),
    email: form.email.trim(),
    deptId: form.deptId,
    jobTitle: form.jobTitle.trim(),
    roleIds: form.roleIds,
    status: form.status,
    remark: form.remark.trim(),
  }

  submitting.value = true
  try {
    if (editingId.value === null) {
      await createUser({ ...payload, username: form.username.trim() })
      ElMessage.success('新增成功')
    } else {
      await updateUser(editingId.value, payload)
      ElMessage.success('保存成功')
    }
    drawerVisible.value = false
    await loadUsers()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

/* ----------------------------- 分配角色 ----------------------------- */

const roleDialogVisible = ref(false)
const roleDialogTarget = ref<UserRow | null>(null)
const selectedRoleIds = ref<number[]>([])
const assigning = ref(false)

async function openRoleDialog(row: UserRow): Promise<void> {
  roleDialogTarget.value = row
  roleDialogVisible.value = true
  try {
    const ids = await getUser(row.id)
    selectedRoleIds.value = ids.roleIds ?? []
  } catch {
    selectedRoleIds.value = []
  }
}

async function handleAssignRoles(): Promise<void> {
  if (!roleDialogTarget.value) {
    return
  }
  assigning.value = true
  try {
    await assignUserRoles(roleDialogTarget.value.id, selectedRoleIds.value)
    ElMessage.success('分配成功')
    roleDialogVisible.value = false
    await loadUsers()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    assigning.value = false
  }
}

/* -------------------------- 启停 / 重置密码 / 删除 -------------------------- */

async function handleToggleStatus(row: UserRow): Promise<void> {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await updateUserStatus(row.id, { status: nextStatus })
    ElMessage.success(nextStatus === 1 ? '启用成功' : '停用成功')
    await loadUsers()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleResetPassword(row: UserRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(
    `确定将用户「${row.username}」的密码重置为默认密码？`,
    '系统提示',
    { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' },
  ).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await resetUserPassword(row.id)
    ElMessage.success('重置成功')
    await loadUsers()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleDelete(row: UserRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除用户「${row.username}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteUser(row.id)
    ElMessage.success('删除成功')
    await loadUsers()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

/* ------------------------------ 批量导入 ------------------------------ */

const importDialogVisible = ref(false)
const importing = ref(false)
const importResult = ref<UserImportResult | null>(null)

/**
 * 选择表格文件即上传（保持一致：点「用户导入」直接开文件选择框，没有中间弹窗）。
 * 上传完成后无论成功失败都弹结果框：失败时逐行列出原因，成功时给出条数。
 */
async function handleImportFile(uploadFile: UploadFile): Promise<void> {
  const file = uploadFile.raw
  if (!file) {
    return
  }
  importing.value = true
  try {
    importResult.value = await importUsers(file)
    importDialogVisible.value = true
    if (importResult.value.successCount > 0) {
      await loadUsers()
    }
  } catch {
    // 提示由 axios 拦截器统一处理（文件格式不对、表格解析失败等）
  } finally {
    importing.value = false
  }
}

/** 超管账号不允许停用与删除，与后端守卫保持一致（后端仍会挡一次） */
function canToggleStatus(row: UserRow): boolean {
  return row.isAdmin !== 1
}

function canDelete(row: UserRow): boolean {
  return row.isAdmin !== 1
}
</script>

<template>
  <div class="user-page">
    <el-card class="user-page__tree" shadow="never">
      <template #header>
        <div class="tree-header">
          <span>部门树</span>
          <el-button link aria-label="刷新部门树" @click="loadDeptOptions">刷新</el-button>
        </div>
      </template>
      <el-input
        v-model="deptKeyword"
        clearable
        placeholder="搜索部门"
        class="dept-search"
        @input="handleDeptSearch"
        @clear="handleDeptSearch"
      />
      <button
        type="button"
        class="all-users"
        :class="{ 'is-active': selectedDeptId === null }"
        @click="handleDeptSelect(null)"
      >全部用户</button>
      <el-tree
        ref="deptTreeRef"
        :data="deptTree"
        node-key="id"
        default-expand-all
        highlight-current
        :expand-on-click-node="false"
        :filter-node-method="filterDeptNode"
        @node-click="handleDeptSelect"
      >
        <template #default="{ data }">
          <span class="dept-node-label" :class="{ 'node-disabled': data.status === 0 }">
            <span>{{ data.deptName }}</span>
            <span class="dept-node-count">{{ data.userCount ?? 0 }}</span>
          </span>
        </template>
      </el-tree>
    </el-card>

    <el-card class="user-page__list" shadow="never">
      <FilterLayout
        :expanded="false"
        title="用户列表"
        @search="handleSearch"
        @reset="handleReset"
      >
        <template #toolbar>
          <el-button v-if="canManageUsers" v-permission="'system:user:add'" type="primary" @click="openCreate">新增用户</el-button>
          <el-upload
            v-if="canManageUsers"
            v-permission="'system:user:add'"
            :auto-upload="false"
            :show-file-list="false"
            accept=".xlsx,.xls"
            :on-change="handleImportFile"
          >
            <el-button :loading="importing">用户导入</el-button>
          </el-upload>
        </template>

        <template #primary>
          <el-form-item label="登录账号">
            <el-input v-model="query.username" placeholder="登录账号" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="真实姓名">
            <el-input v-model="query.realName" placeholder="真实姓名" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" placeholder="状态" clearable>
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </template>

      </FilterLayout>

      <el-table
        ref="userTableRef"
        scrollbar-always-on
        table-layout="fixed"
        v-loading="loading"
        :data="tableData"
        border
      >
        <el-table-column prop="username" label="登录账号" min-width="110" />
        <el-table-column prop="realName" label="真实姓名" min-width="100" />
        <el-table-column prop="mobile" label="手机号" min-width="120" />
        <el-table-column prop="email" label="邮箱" min-width="160" show-overflow-tooltip />
        <el-table-column prop="deptName" label="部门" min-width="110" />
        <el-table-column prop="jobTitle" label="岗位/职务" min-width="110" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="lastLoginTime" label="最后登录" min-width="160" />
        <el-table-column prop="createdAt" label="创建时间" min-width="160" />
        <el-table-column v-if="canManageUsers" label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'system:user:assignRole'" link type="primary" @click="openRoleDialog(row)">
              角色
            </el-button>
            <el-button v-permission="'system:user:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="canToggleStatus(row)"
              v-permission="'system:user:updateStatus'"
              link
              type="primary"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button
              v-permission="'system:user:resetPassword'"
              link
              type="primary"
              @click="handleResetPassword(row)"
            >
              重置密码
            </el-button>
            <el-button v-if="canDelete(row)" v-permission="'system:user:delete'" link type="danger" @click="handleDelete(row)">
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
        @size-change="handleSearch"
        @current-change="loadUsers"
      />
    </el-card>

    <!-- 新增 / 编辑用户 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="登录账号" prop="username">
          <el-input v-model="form.username" :readonly="editingId !== null" maxlength="64" />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input v-model="form.realName" maxlength="64" />
        </el-form-item>
        <el-form-item label="手机号" prop="mobile">
          <el-input v-model="form.mobile" maxlength="32" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" maxlength="128" />
        </el-form-item>
        <el-form-item label="部门">
          <el-select v-model="form.deptId" placeholder="部门" clearable class="full-width">
            <el-option v-for="dept in deptOptions" :key="dept.id" :label="dept.deptName" :value="dept.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="岗位/职务">
          <el-input v-model="form.jobTitle" maxlength="64" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple placeholder="角色" class="full-width">
            <el-option v-for="role in roleOptions" :key="role.id" :label="role.roleName" :value="role.id" />
          </el-select>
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

    <!-- 分配角色：角色名称（编码），与页面展示口径一致 -->
    <el-dialog v-model="roleDialogVisible" title="分配角色" width="420px">
      <p class="dialog-subtitle">
        {{ roleDialogTarget?.username }} / {{ roleDialogTarget?.realName }}
      </p>
      <el-checkbox-group v-model="selectedRoleIds" class="role-list">
        <el-checkbox v-for="role in roleOptions" :key="role.id" :value="role.id">
          {{ role.roleName }}（{{ role.roleCode }}）
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="assigning" @click="handleAssignRoles">确定</el-button>
      </template>
    </el-dialog>

    <!-- 导入结果：成功给条数，失败逐行给原因 -->
    <el-dialog v-model="importDialogVisible" title="导入结果" width="560px">
      <template v-if="importResult">
        <p>表格数据共 {{ importResult.totalRows }} 行：成功 {{ importResult.successCount }} 条，失败 {{ importResult.failureCount }} 条。</p>
        <p v-if="importResult.failureCount > 0" class="import-tip">
          有问题的行已跳过，成功导入的用户已加入列表；请按行号修正后重新导入。
        </p>
        <el-table scrollbar-always-on v-if="importResult.errors.length" :data="importResult.errors" border max-height="320">
          <el-table-column prop="rowNum" label="行号" width="80" />
          <el-table-column prop="message" label="原因" />
        </el-table>
      </template>
      <template #footer>
        <el-button type="primary" @click="importDialogVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.user-page {
  display: flex;
  gap: 12px;
  align-items: stretch;
  width: 100%;
  max-width: 100%;
  height: max(480px, calc(100vh - 356px));
  min-height: 0;
  overflow: hidden;
  box-sizing: border-box;
}

.user-page__tree {
  display: flex;
  flex: 0 0 260px;
  flex-direction: column;
  width: 260px;
  min-width: 260px;
  max-height: calc(100vh - 174px);
  min-height: 0;
  box-sizing: border-box;
}

.user-page__list {
  display: flex;
  flex: 1 1 0;
  flex-direction: column;
  width: calc(100% - 272px);
  min-width: 0;
  max-height: calc(100vh - 174px);
  min-height: 0;
  overflow: hidden;
  box-sizing: border-box;
}

.user-page__tree :deep(.el-card__body) {
  min-height: 0;
  overflow: auto;
}

.user-page__list :deep(.el-card__body) {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.user-page__list :deep(.el-table) {
  flex: 1;
  width: 100%;
  min-width: 0;
  min-height: 0;
}

.user-page__list :deep(.el-table__inner-wrapper),
.user-page__tree :deep(.el-tree) {
  width: 100%;
}

.tree-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.dept-search {
  margin-bottom: 8px;
}

.all-users {
  display: block;
  width: 100%;
  padding: 7px 8px;
  color: var(--el-color-primary);
  text-align: center;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 4px;
}

.all-users:hover,
.all-users.is-active {
  background: var(--el-color-primary-light-9);
}

.node-disabled {
  color: var(--el-text-color-disabled);
}

.dept-node-label {
  display: flex;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.dept-node-count {
  color: var(--el-text-color-secondary);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.full-width {
  width: 100%;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.dialog-subtitle {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.role-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.import-tip {
  margin: 4px 0 12px;
  font-size: 13px;
  color: var(--el-color-warning);
}

@media (max-width: 1180px) {
  .user-page {
    display: block;
    height: auto;
  }

  .user-page__tree {
    width: 100%;
    min-width: 0;
    max-height: 320px;
    margin-bottom: 12px;
  }

  .user-page__list {
    width: 100%;
    height: max(480px, calc(100vh - 356px));
    max-height: none;
    min-height: 480px;
  }
}
</style>
