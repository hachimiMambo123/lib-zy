<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import { createTag, deleteTag, listTags, updateTag } from '@/api/document'
import type { Tag } from '@/types/document-config'

/**
 * 标签管理（需求 M05-015 ~ M05-017）。
 *
 * 结构与交互对照线上 /tagManagement：列表（标签名称、颜色、备注）+ 新增标签按钮 +
 * 行操作（编辑、删除）；新增/编辑是抽屉（标签名称、标签颜色、备注）。
 *
 * 两处与线上的差异（都记在 docs/页面清单.md）：①线上抽屉里还有「标签编码」、列表页也有「备注」列，
 * 但结构定义里 doc_tag 没有对应列，按"结构以 doc_center.sql 为准"不实现；
 * ②列表多一列「使用文档数」并作为删除前的提示依据（线上只给了删除按钮，看不出校验）。
 */
defineOptions({ name: 'DocTagIndex' })

const loading = ref(false)
const tableData = ref<Tag[]>([])

const drawerVisible = ref(false)
const drawerTitle = ref('新增标签')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  tagName: '',
  color: '#409eff',
})

const rules: FormRules = {
  tagName: [
    { required: true, message: '请输入标签名称', trigger: 'blur' },
    { max: 64, message: '标签名称不能超过 64 个字符', trigger: 'blur' },
  ],
}

onMounted(loadTags)

async function loadTags(): Promise<void> {
  loading.value = true
  try {
    tableData.value = await listTags()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function openCreate(): void {
  editingId.value = null
  drawerTitle.value = '新增标签'
  form.tagName = ''
  form.color = '#409eff'
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

function openEdit(row: Tag): void {
  editingId.value = row.id
  drawerTitle.value = '编辑标签'
  form.tagName = row.tagName
  form.color = row.color ?? '#409eff'
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  submitting.value = true
  try {
    if (editingId.value === null) {
      await createTag({ tagName: form.tagName.trim(), color: form.color })
      ElMessage.success('新增成功')
    } else {
      await updateTag(editingId.value, { tagName: form.tagName.trim(), color: form.color })
      ElMessage.success('保存成功')
    }
    drawerVisible.value = false
    await loadTags()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: Tag): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除标签「${row.tagName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteTag(row.id)
    ElMessage.success('删除成功')
    await loadTags()
  } catch {
    // 还有文档在用时会由服务端拒绝并给出数量
  }
}
</script>

<template>
  <div class="tag-page">
    <el-card shadow="never">
      <div class="card-header">
        <span class="card-header__title">标签管理</span>
        <el-button v-permission="'doc:tag:add'" type="primary" @click="openCreate">新增标签</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="tableData" border>
        <el-table-column prop="tagName" label="标签名称" min-width="180" />
        <el-table-column label="颜色" width="160">
          <template #default="{ row }">
            <span class="color-dot" :style="{ backgroundColor: row.color ?? '#dcdfe6' }"></span>
            {{ row.color || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="使用文档数" width="120">
          <template #default="{ row }">{{ row.documentCount ?? 0 }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button v-permission="'doc:tag:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-permission="'doc:tag:delete'" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="420px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="标签名称" prop="tagName">
          <el-input v-model="form.tagName" maxlength="64" />
        </el-form-item>
        <el-form-item label="标签颜色">
          <el-color-picker v-model="form.color" />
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
.tag-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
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

.color-dot {
  display: inline-block;
  width: 12px;
  height: 12px;
  margin-right: 6px;
  border-radius: 2px;
  vertical-align: middle;
}
</style>
