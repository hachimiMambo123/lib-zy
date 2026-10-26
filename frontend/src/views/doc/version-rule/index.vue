<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import {
  createVersionRule,
  deleteVersionRule,
  pageVersionRules,
  updateVersionRule,
  updateVersionRuleStatus,
} from '@/api/document'
import {
  VERSION_RULE_TYPE_OPTIONS,
  VersionRuleType,
  allowLabel,
  versionRuleTypeLabel,
} from '@/constants/document'
import FilterLayout from '@/components/FilterLayout.vue'
import { statusLabel } from '@/constants/system'
import type { VersionRule } from '@/types/document-config'

/**
 * 版本规则（需求 M06-001、M06-002）。
 *
 * 页面结构：
 *   - 筛选：规则名称、规则编码、规则类型、状态 + 查询 / 重置；
 *   - 顶部：新增规则；
 *   - 列表列：规则名称、规则编码、规则类型、格式模式、初始版本、流水号长度、日期格式、
 *     手工输入、主版本递增、次版本递增、排序、状态、描述（+ 操作）；
 *   - 行操作：编辑、停用/启用、删除；
 *   - 新增/编辑是抽屉：规则名称*、规则编码*、规则类型*、格式模式、正则表达式、初始版本、
 *     流水号长度、日期格式、允许手工输入、主版本递增、次版本递增、排序号、状态、描述、备注。
 *
 * 三个开关列按既定口径显示「允许 / 禁止」。删除前服务端会检查有没有分类或文档还绑着这条规则。
 */
defineOptions({ name: 'DocVersionRuleIndex' })

const loading = ref(false)
const tableData = ref<VersionRule[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  ruleName: '',
  ruleCode: '',
  ruleType: null as number | null,
  status: null as number | null,
})
const filterExpanded = ref(false)
const moreActive = computed(() => (query.ruleType !== null ? 1 : 0))

onMounted(loadRules)

async function loadRules(): Promise<void> {
  loading.value = true
  try {
    const result = await pageVersionRules({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      ruleName: query.ruleName.trim() || undefined,
      ruleCode: query.ruleCode.trim() || undefined,
      ruleType: query.ruleType,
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
  loadRules()
}

function handleReset(): void {
  query.ruleName = ''
  query.ruleCode = ''
  query.ruleType = null
  query.status = null
  filterExpanded.value = false
  handleSearch()
}

/* ---------------------------- 新增 / 编辑 ---------------------------- */

const drawerVisible = ref(false)
const drawerTitle = ref('新增版本规则')
const submitting = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

const form = reactive({
  ruleName: '',
  ruleCode: '',
  ruleType: VersionRuleType.ALPHA as number,
  formatPattern: '',
  regexPattern: '',
  initialVersion: '',
  seqLength: 0,
  datePattern: '',
  allowManualInput: 0,
  allowMajorIncrement: 0,
  allowMinorIncrement: 0,
  sortNo: 0,
  status: 1,
  description: '',
  remark: '',
})

/** 与后端 DTO 同一套规则；正则与日期格式由服务端编译校验（前端不做半套） */
const rules: FormRules = {
  ruleName: [
    { required: true, message: '请输入规则名称', trigger: 'blur' },
    { max: 128, message: '规则名称不能超过 128 个字符', trigger: 'blur' },
  ],
  ruleCode: [
    { required: true, message: '请输入规则编码', trigger: 'blur' },
    { max: 64, message: '规则编码不能超过 64 个字符', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]+$/, message: '规则编码只能包含字母、数字与下划线', trigger: 'blur' },
  ],
}

/** 日期流水规则要填流水号长度与日期格式，其它类型留空即可 */
function showDateFields(): boolean {
  return form.ruleType === VersionRuleType.DATE_SEQ
}

function openCreate(): void {
  editingId.value = null
  drawerTitle.value = '新增版本规则'
  form.ruleName = ''
  form.ruleCode = ''
  form.ruleType = VersionRuleType.ALPHA
  form.formatPattern = ''
  form.regexPattern = ''
  form.initialVersion = ''
  form.seqLength = 0
  form.datePattern = ''
  form.allowManualInput = 0
  form.allowMajorIncrement = 0
  form.allowMinorIncrement = 0
  form.sortNo = 0
  form.status = 1
  form.description = ''
  form.remark = ''
  drawerVisible.value = true
  formRef.value?.clearValidate()
}

function openEdit(row: VersionRule): void {
  editingId.value = row.id
  drawerTitle.value = '编辑版本规则'
  form.ruleName = row.ruleName
  form.ruleCode = row.ruleCode
  form.ruleType = row.ruleType
  form.formatPattern = row.formatPattern ?? ''
  form.regexPattern = row.regexPattern ?? ''
  form.initialVersion = row.initialVersion ?? ''
  form.seqLength = row.seqLength ?? 0
  form.datePattern = row.datePattern ?? ''
  form.allowManualInput = row.allowManualInput
  form.allowMajorIncrement = row.allowMajorIncrement
  form.allowMinorIncrement = row.allowMinorIncrement
  form.sortNo = row.sortNo
  form.status = row.status
  form.description = row.description ?? ''
  form.remark = row.remark ?? ''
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
  const payload = {
    ruleName: form.ruleName.trim(),
    ruleCode: form.ruleCode.trim(),
    ruleType: form.ruleType,
    formatPattern: form.formatPattern.trim(),
    regexPattern: form.regexPattern.trim(),
    initialVersion: form.initialVersion.trim(),
    seqLength: form.seqLength,
    datePattern: form.datePattern.trim(),
    allowManualInput: form.allowManualInput,
    allowMajorIncrement: form.allowMajorIncrement,
    allowMinorIncrement: form.allowMinorIncrement,
    sortNo: form.sortNo,
    status: form.status,
    description: form.description.trim(),
    remark: form.remark.trim(),
  }

  submitting.value = true
  try {
    if (editingId.value === null) {
      await createVersionRule(payload)
      ElMessage.success('新增成功')
    } else {
      await updateVersionRule(editingId.value, payload)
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

/* ---------------------------- 启停 / 删除 ---------------------------- */

async function handleToggleStatus(row: VersionRule): Promise<void> {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await updateVersionRuleStatus(row.id, nextStatus)
    ElMessage.success(nextStatus === 1 ? '启用成功' : '停用成功')
    await loadRules()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}

async function handleDelete(row: VersionRule): Promise<void> {
  const confirmed = await ElMessageBox.confirm(`确定删除版本规则「${row.ruleName}」？`, '系统提示', {
    type: 'warning',
    confirmButtonText: '确认',
    cancelButtonText: '取消',
  }).catch(() => false)
  if (!confirmed) {
    return
  }
  try {
    await deleteVersionRule(row.id)
    ElMessage.success('删除成功')
    await loadRules()
  } catch {
    // 提示由 axios 拦截器统一处理
  }
}
</script>

<template>
  <div class="rule-page">
    <el-card shadow="never">
      <FilterLayout
        v-model:expanded="filterExpanded"
        title="版本列表"
        has-more
        :more-active="moreActive"
        @search="handleSearch"
        @reset="handleReset"
      >
        <template #toolbar>
          <el-button v-permission="'doc:versionRule:add'" type="primary" @click="openCreate">新增规则</el-button>
        </template>

        <template #primary>
          <el-form-item label="规则名称">
            <el-input v-model="query.ruleName" placeholder="规则名称" clearable />
          </el-form-item>
          <el-form-item label="规则编码">
            <el-input v-model="query.ruleCode" placeholder="规则编码" clearable />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" placeholder="状态" clearable>
              <el-option label="启用" :value="1" />
              <el-option label="停用" :value="0" />
            </el-select>
          </el-form-item>
        </template>

        <template #more>
          <el-form-item label="规则类型">
            <el-select v-model="query.ruleType" placeholder="规则类型" clearable>
              <el-option
                v-for="item in VERSION_RULE_TYPE_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </template>
      </FilterLayout>

    </el-card>

    <el-card class="rule-page__table" shadow="never">
      <el-table scrollbar-always-on v-loading="loading" :data="tableData" border>
        <el-table-column prop="ruleName" label="规则名称" min-width="140" />
        <el-table-column prop="ruleCode" label="规则编码" min-width="150" />
        <el-table-column label="规则类型" width="140">
          <template #default="{ row }">{{ versionRuleTypeLabel(row.ruleType) }}</template>
        </el-table-column>
        <el-table-column prop="formatPattern" label="格式模式" width="150" />
        <el-table-column prop="initialVersion" label="初始版本" width="100" />
        <el-table-column prop="seqLength" label="流水号长度" width="110" />
        <el-table-column prop="datePattern" label="日期格式" width="110" />
        <el-table-column label="手工输入" width="100">
          <template #default="{ row }">{{ allowLabel(row.allowManualInput) }}</template>
        </el-table-column>
        <el-table-column label="主版本递增" width="110">
          <template #default="{ row }">{{ allowLabel(row.allowMajorIncrement) }}</template>
        </el-table-column>
        <el-table-column label="次版本递增" width="110">
          <template #default="{ row }">{{ allowLabel(row.allowMinorIncrement) }}</template>
        </el-table-column>
        <el-table-column prop="sortNo" label="排序" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'doc:versionRule:edit'" link type="primary" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button v-permission="'doc:versionRule:updateStatus'" link type="warning"
                       @click="handleToggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button v-permission="'doc:versionRule:delete'" link type="danger" @click="handleDelete(row)">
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
      <el-form ref="formRef" :model="form" :rules="rules" label-width="104px">
        <el-form-item label="规则名称" prop="ruleName">
          <el-input v-model="form.ruleName" maxlength="128" placeholder="请输入规则名称" />
        </el-form-item>
        <el-form-item label="规则编码" prop="ruleCode">
          <el-input v-model="form.ruleCode" maxlength="64" placeholder="请输入规则编码" />
        </el-form-item>
        <el-form-item label="规则类型">
          <el-select v-model="form.ruleType" class="full-width" placeholder="请选择规则类型">
            <el-option
              v-for="item in VERSION_RULE_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="格式模式">
          <el-input v-model="form.formatPattern" maxlength="128" placeholder="如 {MAJOR}.{MINOR}" />
        </el-form-item>
        <el-form-item label="正则表达式">
          <el-input v-model="form.regexPattern" maxlength="255" placeholder="版本号校验正则" />
        </el-form-item>
        <el-form-item label="初始版本">
          <el-input v-model="form.initialVersion" maxlength="64" placeholder="如 A、1.0" />
        </el-form-item>
        <el-form-item v-if="showDateFields() || form.seqLength > 0" label="流水号长度">
          <el-input-number v-model="form.seqLength" :min="0" :max="10" controls-position="right" />
        </el-form-item>
        <el-form-item v-if="showDateFields()" label="日期格式">
          <el-input v-model="form.datePattern" maxlength="32" placeholder="如 yyyyMMdd" />
        </el-form-item>
        <el-form-item label="允许手工输入">
          <el-switch v-model="form.allowManualInput" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="主版本递增">
          <el-switch v-model="form.allowMajorIncrement" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="次版本递增">
          <el-switch v-model="form.allowMinorIncrement" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortNo" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" maxlength="500" show-word-limit
                    placeholder="规则描述" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit
                    placeholder="备注信息" />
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
.rule-page {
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

.filter-bar :deep(.el-form-item) {
  margin-bottom: 0;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.full-width {
  width: 100%;
}
</style>
