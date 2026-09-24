<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'

import { pageOperLogs } from '@/api/audit'
import {
  OPER_BIZ_TYPE_OPTIONS,
  OPER_MODULE_OPTIONS,
  RESULT_OPTIONS,
  operBizTypeLabel,
  operModuleLabel,
  resultLabel,
  resultTagType,
} from '@/constants/audit'
import type { OperLogRow } from '@/types/audit'

/**
 * 操作日志（需求 M08-002、M08-003）。
 *
 * 列按线上 /operLogs：日志ID、模块名称、业务类型、业务ID、操作人、结果、错误信息、
 * 客户端IP、操作时间。**没有请求方法/请求URI两列**：AGENTS.md 第 7 节与需求 M08 的业务规则
 * 都要求"不向前端暴露底层请求细节"，这两列在库里照常写入、排障时可查库，但不出现在页面上
 * （线上把这两列摆在列表里，本项目按规则不展示，差异记在 `docs/页面清单.md`）。
 *
 * 模块名称与业务类型库里存的是码值、页面显示中文；筛选项用下拉（线上是文本输入，
 * 要按码值输入才查得到），业务类型下拉可搜索。
 */
defineOptions({ name: 'LogOperIndex' })

const loading = ref(false)
const tableData = ref<OperLogRow[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  moduleName: '',
  bizType: '',
  bizId: null as number | null,
  operatorName: '',
  operationResult: null as number | null,
})

onMounted(loadLogs)

async function loadLogs(): Promise<void> {
  loading.value = true
  try {
    const result = await pageOperLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      moduleName: query.moduleName || undefined,
      bizType: query.bizType || undefined,
      bizId: query.bizId,
      operatorName: query.operatorName.trim() || undefined,
      operationResult: query.operationResult,
      beginDate: dateRange.value?.[0],
      endDate: dateRange.value?.[1],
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
  void loadLogs()
}

function handleReset(): void {
  query.moduleName = ''
  query.bizType = ''
  query.bizId = null
  query.operatorName = ''
  query.operationResult = null
  dateRange.value = null
  handleSearch()
}
</script>

<template>
  <div class="log-page">
    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="模块名称">
          <el-select v-model="query.moduleName" placeholder="模块名称" clearable style="width: 140px">
            <el-option
              v-for="item in OPER_MODULE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="业务类型">
          <el-select v-model="query.bizType" placeholder="业务类型" clearable filterable style="width: 180px">
            <el-option
              v-for="item in OPER_BIZ_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="业务ID">
          <el-input v-model.number="query.bizId" placeholder="业务ID" clearable style="width: 120px" />
        </el-form-item>
        <el-form-item label="操作人">
          <el-input v-model="query.operatorName" placeholder="操作人" clearable style="width: 130px" />
        </el-form-item>
        <el-form-item label="操作结果">
          <el-select v-model="query.operationResult" placeholder="操作结果" clearable style="width: 120px">
            <el-option v-for="item in RESULT_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="操作时间">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="log-page__table" shadow="never">
      <el-table v-loading="loading" :data="tableData" border>
        <el-table-column prop="id" label="日志ID" width="90" />
        <el-table-column label="模块名称" width="110">
          <template #default="{ row }">{{ operModuleLabel(row.moduleName) }}</template>
        </el-table-column>
        <el-table-column label="业务类型" min-width="150">
          <template #default="{ row }">
            <el-tooltip :content="row.bizType" placement="top">
              <span>{{ operBizTypeLabel(row.bizType) }}</span>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="业务ID" width="100">
          <template #default="{ row }">{{ row.bizId ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="120">
          <template #default="{ row }">{{ row.operatorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag :type="resultTagType(row.operationResult)" size="small">
              {{ resultLabel(row.operationResult) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="错误信息" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.errorMsg || '-' }}</template>
        </el-table-column>
        <el-table-column label="客户端IP" width="140">
          <template #default="{ row }">{{ row.ip || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作时间" width="180">
          <template #default="{ row }">{{ row.createdAt || '-' }}</template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pagination"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="loadLogs"
        @size-change="handleSearch"
      />
    </el-card>
  </div>
</template>

<style scoped>
.log-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* 筛选项换行时留出行间距：inline 表单项本身只靠 margin-bottom 撑行距，
   改成 flex + row-gap 后，最后一行不会多出空档，查询/重置也不会顶在上一行控件下面 */
.log-page :deep(.el-form) {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  row-gap: 12px;
}

.log-page :deep(.el-form-item) {
  margin-bottom: 0;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
