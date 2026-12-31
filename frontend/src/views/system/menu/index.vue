<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import { createMenu, deleteMenu, getMenu, getMenuTree, updateMenu } from '@/api/system'
import { MENU_TYPE_OPTIONS, menuTypeLabel, statusLabel } from '@/constants/system'
import type { MenuNode } from '@/types/system'

/**
 * 菜单管理（需求 M03-013 / M03-014）。
 *
 * 页面结构：
 *   - 顶部：新增菜单、刷新；
 *   - 树形表格列：菜单名称、类型、路由路径、组件路径、权限标识、排序、可见、状态；
 *   - 行操作：新增子项、编辑、删除；
 *   - 新增/编辑是抽屉：上级菜单、菜单名称（必填）、菜单类型、路由路径、组件路径、权限标识、图标、
 *     排序、状态、可见、备注。
 *
 * 三者关系：目录/菜单决定左侧导航与前端动态路由（path + component），
 * 按钮/接口只承载权限标识（permission_code）用于按钮显隐与接口鉴权。
 * 因此改权限标识或启停状态后，后端会让相关用户重新登录，避免旧会话继续用过期权限。
 */
defineOptions({ name: 'SystemMenuIndex' })

const loading = ref(false)
const menuTree = ref<MenuNode[]>([])
const expandedKeys = ref<number[]>([])

onMounted(loadTree)

async function loadTree(): Promise<void> {
  loading.value = true
  try {
    menuTree.value = await getMenuTree()
    // 默认全部展开：菜单节点不多，展开后一眼能看全层级
    expandedKeys.value = collectIds(menuTree.value)
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function collectIds(nodes: MenuNode[]): number[] {
  const ids: number[] = []
  const walk = (list: MenuNode[]): void => {
    for (const node of list) {
      ids.push(node.id)
      if (node.children?.length) {
        walk(node.children)
      }
    }
  }
  walk(nodes)
  return ids
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增菜单')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const loadingEditId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  parentId: null as number | null,
  menuName: '',
  menuType: 1,
  path: '',
  component: '',
  permissionCode: '',
  icon: '',
  sortNo: 0,
  visible: 1,
  status: 1,
  remark: '',
})

/** 与后端 DTO 同一套规则：只有菜单名称必填 */
const rules: FormRules = {
  menuName: [
    { required: true, message: '请输入菜单名称', trigger: 'blur' },
    { max: 128, message: '菜单名称长度不能超过 128 个字符', trigger: 'blur' },
  ],
}

/** 上级菜单下拉：扁平展示，用缩进体现层级 */
const menuFlatOptions = computed(() => {
  const flat: Array<{ id: number; label: string }> = []
  const walk = (nodes: MenuNode[], depth: number): void => {
    for (const node of nodes) {
      flat.push({ id: node.id, label: `${'—'.repeat(depth)}${node.menuName}` })
      if (node.children?.length) {
        walk(node.children, depth + 1)
      }
    }
  }
  walk(menuTree.value, 0)
  return flat
})

/** 只有目录与菜单需要填路由与组件：按钮、接口填了也不参与导航 */
const requiresRoute = computed(() => form.menuType === 1 || form.menuType === 2)

function openCreate(parentId: number | null, title: string): void {
  editingId.value = null
  drawerTitle.value = title
  form.parentId = parentId
  form.menuName = ''
  form.menuType = parentId === null ? 1 : 2
  form.path = ''
  form.component = ''
  form.permissionCode = ''
  form.icon = ''
  form.sortNo = 0
  form.visible = 1
  form.status = 1
  form.remark = ''
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

async function openEdit(row: MenuNode): Promise<void> {
  if (loadingEditId.value !== null) {
    return
  }
  loadingEditId.value = row.id
  try {
    const detail = await getMenu(row.id)
    editingId.value = row.id
    drawerTitle.value = '编辑菜单'
    form.parentId = detail.parentId === 0 ? null : detail.parentId
    form.menuName = detail.menuName
    form.menuType = detail.menuType
    form.path = detail.path ?? ''
    form.component = detail.component ?? ''
    form.permissionCode = detail.permissionCode ?? ''
    form.icon = detail.icon ?? ''
    form.sortNo = detail.sortNo
    form.visible = detail.visible
    form.status = detail.status
    form.remark = detail.remark ?? ''
    drawerVisible.value = true
    formRef.value?.clearValidate()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loadingEditId.value = null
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
    menuName: form.menuName.trim(),
    menuType: form.menuType,
    path: form.path.trim(),
    component: form.component.trim(),
    permissionCode: form.permissionCode.trim(),
    icon: form.icon.trim(),
    sortNo: form.sortNo,
    visible: form.visible,
    status: form.status,
    remark: form.remark.trim(),
  }

  submitting.value = true
  try {
    if (editingId.value === null) {
      await createMenu(payload)
      ElMessage.success('新增成功')
    } else {
      await updateMenu(editingId.value, payload)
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

async function handleDelete(row: MenuNode): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除菜单「${row.menuName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteMenu(row.id)
    ElMessage.success('删除成功')
    await loadTree()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}
</script>

<template>
  <div class="page">
    <el-card shadow="never">
      <div class="toolbar">
        <el-button
          v-permission="'system:menu:add'"
          type="primary"
          :disabled="loadingEditId !== null"
          @click="openCreate(null, '新增菜单')"
        >
          新增菜单
        </el-button>
        <el-button @click="loadTree">刷新</el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="menuTree"
        border
        row-key="id"
        :tree-props="{ children: 'children' }"
        :default-expand-all="false"
        :expand-row-keys="expandedKeys"
      >
        <el-table-column prop="menuName" label="菜单名称" min-width="180" />
        <el-table-column label="类型" width="80">
          <template #default="{ row }">{{ menuTypeLabel(row.menuType) }}</template>
        </el-table-column>
        <el-table-column prop="path" label="路由路径" min-width="150" />
        <el-table-column prop="component" label="组件路径" min-width="170" />
        <el-table-column prop="permissionCode" label="权限标识" min-width="180" />
        <el-table-column prop="sortNo" label="排序" width="70" />
        <el-table-column label="可见" width="70">
          <template #default="{ row }">{{ row.visible === 1 ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button
              v-permission="'system:menu:add'"
              link
              type="primary"
              :disabled="loadingEditId !== null"
              @click="openCreate(row.id, '新增子项')"
            >
              新增子项
            </el-button>
            <el-button
              v-permission="'system:menu:edit'"
              link
              type="primary"
              :loading="loadingEditId === row.id"
              :disabled="loadingEditId !== null && loadingEditId !== row.id"
              @click="openEdit(row)"
            >
              编辑
            </el-button>
            <el-button v-permission="'system:menu:delete'" link type="danger" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-drawer id="menu-editor-drawer" v-model="drawerVisible" :title="drawerTitle" size="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="上级菜单">
          <el-select
            v-model="form.parentId"
            append-to="#menu-editor-drawer"
            placeholder="顶级菜单"
            clearable
            filterable
            class="full-width"
          >
            <el-option v-for="item in menuFlatOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="菜单名称" prop="menuName">
          <el-input v-model="form.menuName" maxlength="128" />
        </el-form-item>
        <el-form-item label="菜单类型">
          <el-select v-model="form.menuType" append-to="#menu-editor-drawer" class="full-width">
            <el-option v-for="item in MENU_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="requiresRoute" label="路由路径">
          <el-input v-model="form.path" maxlength="255" placeholder="/system/users" />
        </el-form-item>
        <el-form-item v-if="requiresRoute" label="组件路径">
          <el-input v-model="form.component" maxlength="255" placeholder="system/user/index" />
        </el-form-item>
        <el-form-item label="权限标识">
          <el-input v-model="form.permissionCode" maxlength="128" placeholder="system:user:view" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="form.icon" maxlength="128" placeholder="Element Plus 图标名，如 User" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="可见">
          <el-switch v-model="form.visible" :active-value="1" :inactive-value="0" />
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
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.full-width {
  width: 100%;
}
</style>
