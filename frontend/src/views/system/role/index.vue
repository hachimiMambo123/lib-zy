<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

/**
 * 角色管理（模块三 · 需求 M03-005）。
 *
 * 页面结构：
 *   - 筛选：角色名称 / 权限字符 / 状态三条件下拉+输入；
 *   - 列表列：序号、角色名称、权限字符、数据范围、排序号、状态、创建时间（+ 操作）；
 *   - 新增 / 编辑共用一个抽屉表单，权限字符唯一且创建后不可改（删除前被引用会拦截）；
 *   - 三个行级动作：分配菜单（树形勾选，父子级联动默认关闭、逐项勾选）、
 *     分配部门范围（仅数据范围为「自定义部门」时生效，弹部门树勾选）、启停切换；
 *   - 删除仅对未被用户引用的角色放行，引用人数在删除确认前由服务端返回并提示。
 *
 * 数据范围（全部 / 本部门及下级 / 本部门 / 仅本人 / 自定义部门）在服务端
 * 按部门层级推导后用于文档类业务数据的可见性裁剪；系统管理自身按权限标识控制，不参与裁剪。
 * 菜单授权与部门范围授权立即生效（下次请求即按新权限判定），不要求用户重新登录。
 */

import {
  assignRoleDeptScopes,
  assignRoleMenus,
  createRole,
  deleteRole,
  getDeptTree,
  getMenuTree,
  getRole,
  getRoleDeptScopes,
  getRoleMenus,
  pageRoles,
  updateRole,
  updateRoleStatus,
} from '@/api/system'
import FilterLayout from '@/components/FilterLayout.vue'
import { DATA_SCOPE_OPTIONS, STATUS_OPTIONS, dataScopeLabel, statusLabel } from '@/constants/system'
import type { DeptNode, MenuNode, RoleRow } from '@/types/system'

/**
 * 角色管理（需求 M03-015 ~ M03-019）。
 *
 * 页面结构：
 *   - 筛选：角色名称、角色编码、状态 + 查询 / 重置；列表列：角色名称、角色编码、数据范围、状态、备注、创建时间；
 *   - 行操作：菜单、部门范围、编辑、停用/启用、删除；
 *   - 新增/编辑是抽屉：角色名称、角色编码（都必填）、数据范围、状态、备注；
 *   - 「菜单」与「部门范围」各是一个抽屉，里面是带复选框的树，保存即整表覆盖。
 *
 * 树的勾选模式（界面上叫「父子级联动」）：默认**不联动**（逐个勾选），
 * 因为"只授目录与菜单、不授下面的按钮"这种授权在联动模式下表达不出来——
 * 勾上父节点会连带勾上全部子节点，回显时也只能把整棵子树还原成"全选"。
 * 需要"勾上目录等于授予整棵子树"时打开联动开关即可；保存时联动模式会一并提交半选的父节点，
 * 保证授权后的导航树能完整渲染出层级。
 *
 * 角色权限一变化，后端会让该角色下所有用户的会话失效，
 * 因此保存菜单/部门范围后，相关用户需要重新登录。
 */
defineOptions({ name: 'SystemRoleIndex' })

const loading = ref(false)
const tableData = ref<RoleRow[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  roleName: '',
  roleCode: '',
  status: null as number | null,
})

onMounted(loadRoles)

async function loadRoles(): Promise<void> {
  loading.value = true
  try {
    const result = await pageRoles({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      roleName: query.roleName.trim() || undefined,
      roleCode: query.roleCode.trim() || undefined,
      status: query.status,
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
  loadRoles()
}

function handleReset(): void {
  query.roleName = ''
  query.roleCode = ''
  query.status = null
  handleSearch()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增角色')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  roleName: '',
  roleCode: '',
  dataScope: 4,
  status: 1,
  remark: '',
})

/** 与后端 DTO 同一套规则 */
const rules: FormRules = {
  roleName: [
    { required: true, message: '请输入角色名称', trigger: 'blur' },
    { max: 64, message: '角色名称长度不能超过 64 个字符', trigger: 'blur' },
  ],
  roleCode: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { min: 2, max: 64, message: '角色编码长度需为 2-64 个字符', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]+$/, message: '角色编码只能包含字母、数字和下划线', trigger: 'blur' },
  ],
}

function openCreate(): void {
  editingId.value = null
  drawerTitle.value = '新增角色'
  form.roleName = ''
  form.roleCode = ''
  form.dataScope = 4
  form.status = 1
  form.remark = ''
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

async function openEdit(row: RoleRow): Promise<void> {
  editingId.value = row.id
  drawerTitle.value = '编辑角色'
  drawerVisible.value = true
  formRef.value?.clearValidate()
  try {
    const detail = await getRole(row.id)
    form.roleName = detail.roleName
    form.roleCode = detail.roleCode
    form.dataScope = detail.dataScope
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
    roleName: form.roleName.trim(),
    roleCode: form.roleCode.trim(),
    dataScope: form.dataScope,
    status: form.status,
    remark: form.remark.trim(),
  }

  submitting.value = true
  try {
    if (editingId.value === null) {
      await createRole(payload)
      ElMessage.success('新增成功')
    } else {
      await updateRole(editingId.value, payload)
      ElMessage.success('保存成功')
    }
    drawerVisible.value = false
    await loadRoles()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

/* ------------------------------ 分配菜单 ------------------------------ */

const menuDrawerVisible = ref(false)
const menuTree = ref<MenuNode[]>([])
const menuTreeRef = ref()
const menuTreeProps = { label: 'menuName', children: 'children' }
const menuLinkage = ref(false)
const assigningMenus = ref(false)
const menuTarget = ref<RoleRow | null>(null)

async function openMenuDrawer(row: RoleRow): Promise<void> {
  menuTarget.value = row
  menuLinkage.value = false
  menuDrawerVisible.value = true
  try {
    const [tree, checkedIds] = await Promise.all([getMenuTree(), getRoleMenus(row.id)])
    menuTree.value = tree
    // 树渲染完成后再回显勾选状态
    await nextTick()
    menuTreeRef.value?.setCheckedKeys(checkedIds)
  } catch {
    menuTree.value = []
  }
}

async function handleAssignMenus(): Promise<void> {
  if (!menuTarget.value || !menuTreeRef.value) {
    return
  }
  assigningMenus.value = true
  try {
    const checked = menuTreeRef.value.getCheckedKeys() as number[]
    // 联动模式下把半选的父节点一并提交，否则授权后导航树里挂不出目录层级
    const halfChecked = menuLinkage.value ? (menuTreeRef.value.getHalfCheckedKeys() as number[]) : []
    await assignRoleMenus(menuTarget.value.id, [...checked, ...halfChecked])
    ElMessage.success('分配成功')
    menuDrawerVisible.value = false
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    assigningMenus.value = false
  }
}

/* ---------------------------- 分配部门范围 ---------------------------- */

const deptDrawerVisible = ref(false)
const deptTree = ref<DeptNode[]>([])
const deptTreeRef = ref()
const deptTreeProps = { label: 'deptName', children: 'children' }
const deptLinkage = ref(false)
const assigningDepts = ref(false)
const deptTarget = ref<RoleRow | null>(null)

async function openDeptDrawer(row: RoleRow): Promise<void> {
  deptTarget.value = row
  deptLinkage.value = false
  deptDrawerVisible.value = true
  try {
    const [tree, checkedIds] = await Promise.all([getDeptTree(), getRoleDeptScopes(row.id)])
    deptTree.value = tree
    await nextTick()
    deptTreeRef.value?.setCheckedKeys(checkedIds)
  } catch {
    deptTree.value = []
  }
}

async function handleAssignDepts(): Promise<void> {
  if (!deptTarget.value || !deptTreeRef.value) {
    return
  }
  assigningDepts.value = true
  try {
    const checked = deptTreeRef.value.getCheckedKeys() as number[]
    const halfChecked = deptLinkage.value ? (deptTreeRef.value.getHalfCheckedKeys() as number[]) : []
    await assignRoleDeptScopes(deptTarget.value.id, [...checked, ...halfChecked])
    ElMessage.success('分配成功')
    deptDrawerVisible.value = false
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    assigningDepts.value = false
  }
}

/* ------------------------- 启停 / 删除 ------------------------- */

async function handleToggleStatus(row: RoleRow): Promise<void> {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await updateRoleStatus(row.id, { status: nextStatus })
    ElMessage.success(nextStatus === 1 ? '启用成功' : '停用成功')
    await loadRoles()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleDelete(row: RoleRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除角色「${row.roleName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteRole(row.id)
    ElMessage.success('删除成功')
    await loadRoles()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}
</script>

<template>
  <div class="page">
    <el-card shadow="never">
      <FilterLayout title="角色列表" :expanded="false" @search="handleSearch" @reset="handleReset">
        <template #toolbar>
          <el-button v-permission="'system:role:add'" type="primary" @click="openCreate">新增角色</el-button>
        </template>

        <template #primary>
          <el-form-item label="角色名称">
            <el-input v-model="query.roleName" placeholder="角色名称" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="角色编码">
            <el-input v-model="query.roleCode" placeholder="角色编码" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" placeholder="状态" clearable>
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </template>
      </FilterLayout>

      <el-table scrollbar-always-on v-loading="loading" :data="tableData" border>
        <el-table-column prop="roleName" label="角色名称" min-width="120" />
        <el-table-column prop="roleCode" label="角色编码" min-width="130" />
        <el-table-column label="数据范围" min-width="120">
          <template #default="{ row }">{{ dataScopeLabel(row.dataScope) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="创建时间" min-width="160" />
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'system:role:assignMenu'" link type="primary" @click="openMenuDrawer(row)">
              菜单
            </el-button>
            <el-button v-permission="'system:role:assignDeptScope'" link type="primary" @click="openDeptDrawer(row)">
              部门范围
            </el-button>
            <el-button v-permission="'system:role:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-permission="'system:role:updateStatus'" link type="primary" @click="handleToggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button v-permission="'system:role:delete'" link type="danger" @click="handleDelete(row)">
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
        @current-change="loadRoles"
      />
    </el-card>

    <!-- 新增 / 编辑角色 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" maxlength="64" />
        </el-form-item>
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="form.roleCode" maxlength="64" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.dataScope" class="full-width">
            <el-option v-for="item in DATA_SCOPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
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

    <!-- 分配菜单 -->
    <el-drawer v-model="menuDrawerVisible" title="分配菜单" size="480px">
      <p class="dialog-subtitle">{{ menuTarget?.roleName }} / {{ menuTarget?.roleCode }}</p>
      <div class="linkage">
        <span>父子级联动</span>
        <el-switch v-model="menuLinkage" @change="menuTreeRef?.setCheckedKeys(menuTreeRef?.getCheckedKeys() ?? [])" />
      </div>
      <el-tree
        ref="menuTreeRef"
        :data="menuTree"
        :props="menuTreeProps"
        node-key="id"
        show-checkbox
        default-expand-all
        :check-strictly="!menuLinkage"
        :indent="16"
      />
      <template #footer>
        <el-button @click="menuDrawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="assigningMenus" @click="handleAssignMenus">确定</el-button>
      </template>
    </el-drawer>

    <!-- 分配部门范围 -->
    <el-drawer v-model="deptDrawerVisible" title="分配部门范围" size="480px">
      <p class="dialog-subtitle">{{ deptTarget?.roleName }} / {{ deptTarget?.roleCode }}</p>
      <div class="linkage">
        <span>父子级联动</span>
        <el-switch v-model="deptLinkage" @change="deptTreeRef?.setCheckedKeys(deptTreeRef?.getCheckedKeys() ?? [])" />
      </div>
      <el-tree
        ref="deptTreeRef"
        :data="deptTree"
        :props="deptTreeProps"
        node-key="id"
        show-checkbox
        default-expand-all
        :check-strictly="!deptLinkage"
        :indent="16"
      />
      <template #footer>
        <el-button @click="deptDrawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="assigningDepts" @click="handleAssignDepts">确定</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.full-width {
  width: 100%;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.dialog-subtitle {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.linkage {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  font-size: 13px;
}
</style>
