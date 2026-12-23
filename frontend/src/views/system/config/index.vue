<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import { createConfig, deleteConfig, getConfig, pageConfigs, updateConfig } from '@/api/system'
import { STATUS_OPTIONS, VALUE_TYPE_OPTIONS, ValueType, statusLabel, valueTypeLabel } from '@/constants/system'
import FilterLayout from '@/components/FilterLayout.vue'
import { setSearchActivation } from '@/api/search'
import type { ConfigRow } from '@/types/system'

/**
 * 系统配置（需求 M03-020 ~ M03-022）。
 *
 * 页面结构：
 *   - 顶部：新增配置；筛选：配置键、配置名称、状态 + 查询 / 重置；
 *   - 列表列：配置键、配置名称、配置值、值类型、状态、更新时间、备注；
 *   - 行操作：编辑、删除（配置没有独立的启停按钮，状态在编辑里改，保持一致）；
 *   - 新增/编辑是抽屉：配置键、配置名称（都必填）、值类型、状态、配置值（必填）、备注。
 *
 * 配置值按「值类型」校验：数字、布尔（true/false）、JSON 三类由服务端校验，
 * 前端在这里也按同一套规则先挡一次，避免提交后才被打回。
 * 配置值对业务人员不展示（需求 M03-022 的业务规则）；本页是管理员页面，因此按原样显示。
 */
defineOptions({ name: 'SystemConfigIndex' })

const loading = ref(false)
const tableData = ref<ConfigRow[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  configKey: '',
  configName: '',
  status: null as number | null,
})

onMounted(loadConfigs)

async function loadConfigs(): Promise<void> {
  loading.value = true
  try {
    const result = await pageConfigs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      configKey: query.configKey.trim() || undefined,
      configName: query.configName.trim() || undefined,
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
  loadConfigs()
}

function handleReset(): void {
  query.configKey = ''
  query.configName = ''
  query.status = null
  handleSearch()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增配置')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const searchSetting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  configKey: '',
  configName: '',
  valueType: ValueType.TEXT as number,
  configValue: '',
  status: 1,
  remark: '',
})

/** 配置值按值类型校验，规则与后端 ConfigService 一致 */
function validateConfigValue(_rule: unknown, value: string, callback: (error?: Error) => void): void {
  const text = (value ?? '').trim()
  if (!text) {
    callback(new Error('请输入配置值'))
    return
  }
  if (form.valueType === ValueType.NUMBER && Number.isNaN(Number(text))) {
    callback(new Error('值类型为数字时，配置值必须是数字'))
    return
  }
  if (form.valueType === ValueType.BOOLEAN && !/^(true|false)$/i.test(text)) {
    callback(new Error('值类型为布尔时，配置值只能是 true 或 false'))
    return
  }
  if (form.valueType === ValueType.JSON) {
    try {
      JSON.parse(text)
    } catch {
      callback(new Error('值类型为 JSON 时，配置值必须是合法的 JSON'))
      return
    }
  }
  callback()
}

const rules: FormRules = {
  configKey: [
    { required: true, message: '请输入配置键', trigger: 'blur' },
    { max: 128, message: '配置键长度不能超过 128 个字符', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_.-]+$/,
      message: '配置键只能包含字母、数字、点、下划线和中划线',
      trigger: 'blur',
    },
  ],
  configName: [
    { required: true, message: '请输入配置名称', trigger: 'blur' },
    { max: 128, message: '配置名称长度不能超过 128 个字符', trigger: 'blur' },
  ],
  configValue: [{ validator: validateConfigValue, trigger: 'blur' }],
}

function openCreate(): void {
  searchSetting.value = false
  editingId.value = null
  drawerTitle.value = '新增配置'
  form.configKey = ''
  form.configName = ''
  form.valueType = ValueType.TEXT
  form.configValue = ''
  form.status = 1
  form.remark = ''
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

async function openEdit(row: ConfigRow): Promise<void> {
  searchSetting.value = row.configKey.toLowerCase() === 'ai.search.enabled'
  editingId.value = row.id
  drawerTitle.value = '编辑配置'
  drawerVisible.value = true
  formRef.value?.clearValidate()
  try {
    const detail = await getConfig(row.id)
    form.configKey = detail.configKey
    form.configName = detail.configName
    form.valueType = detail.valueType
    form.configValue = detail.configValue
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
    configKey: form.configKey.trim(),
    configName: form.configName.trim(),
    valueType: form.valueType,
    configValue: form.configValue.trim(),
    status: form.status,
    remark: form.remark.trim(),
  }

  submitting.value = true
  try {
    if (searchSetting.value) {
      const enabled = payload.configValue.toLowerCase() === 'true'
      if (enabled) {
        const confirmed = await ElMessageBox.confirm(
          '启用后，用户有权访问的当前已发布文档正文将发送至配置的云端向量模型；提问与相关正文片段将发送至配置的云端问答模型。系统不保存问答历史。是否确认该数据范围并启用？',
          '确认云端数据范围', { type: 'warning', confirmButtonText: '确认并启用', cancelButtonText: '取消' },
        ).catch(() => false)
        if (!confirmed) return
      }
      await setSearchActivation(enabled, enabled)
      ElMessage.success(enabled ? '智能检索已启用' : '智能检索已关闭')
    } else if (editingId.value === null) {
      await createConfig(payload)
      ElMessage.success('新增成功')
    } else {
      await updateConfig(editingId.value, payload)
      ElMessage.success('保存成功')
    }
    drawerVisible.value = false
    await loadConfigs()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: ConfigRow): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除配置「${row.configName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteConfig(row.id)
    ElMessage.success('删除成功')
    await loadConfigs()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}
</script>

<template>
  <div class="page">
    <el-card shadow="never">
      <FilterLayout title="配置列表" :expanded="false" @search="handleSearch" @reset="handleReset">
        <template #toolbar>
          <el-button v-permission="'system:config:add'" type="primary" @click="openCreate">新增配置</el-button>
        </template>

        <template #primary>
          <el-form-item label="配置键">
            <el-input v-model="query.configKey" placeholder="配置键" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="配置名称">
            <el-input v-model="query.configName" placeholder="配置名称" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" placeholder="状态" clearable>
              <el-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </template>
      </FilterLayout>

      <el-table scrollbar-always-on v-loading="loading" :data="tableData" border>
        <el-table-column prop="configKey" label="配置键" min-width="200" show-overflow-tooltip />
        <el-table-column prop="configName" label="配置名称" min-width="160" />
        <el-table-column prop="configValue" label="配置值" min-width="240" show-overflow-tooltip />
        <el-table-column label="值类型" width="90">
          <template #default="{ row }">{{ valueTypeLabel(row.valueType) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="更新时间" min-width="160" />
        <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'system:config:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.configKey.toLowerCase() !== 'ai.search.enabled'" v-permission="'system:config:delete'" link type="danger" @click="handleDelete(row)">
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
        @current-change="loadConfigs"
      />
    </el-card>

    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="配置键" prop="configKey">
          <el-input v-model="form.configKey" :disabled="searchSetting" maxlength="128" placeholder="doc.maxUploadSizeMb" />
        </el-form-item>
        <el-form-item label="配置名称" prop="configName">
          <el-input v-model="form.configName" :disabled="searchSetting" maxlength="128" />
        </el-form-item>
        <el-form-item label="值类型">
          <el-select v-model="form.valueType" :disabled="searchSetting" class="full-width">
            <el-option v-for="item in VALUE_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :disabled="searchSetting" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="配置值" prop="configValue">
          <el-input v-model="form.configValue" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" :disabled="searchSetting" type="textarea" :rows="3" maxlength="500" show-word-limit />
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

.full-width {
  width: 100%;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
