<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'

import { pageDocChangeLogs } from '@/api/audit'
import FilterLayout from '@/components/FilterLayout.vue'
import { changeTypeLabel } from '@/constants/document'
import type { DocChangeLogRow } from '@/types/audit'

/**
 * 文档变更日志（需求 M08-005、M08-006：展示变更摘要及变更前/变更后信息）。
 *
 * 列：日志ID、文档、版本号、变更类型、变更摘要、操作人、变更前、变更后、变更时间。
 * 文档与版本两列显示编号/名称与版本号，筛选项也按编号与版本号，便于直接定位。
 *
 * 「变更前」「变更后」照原样展示 JSON 快照（空值显示 `-`），鼠标悬停看全文——
 * 这两列放在一起就是"变更前后对比"，比如归档前后、发布前后的字段差。
 * 变更类型是下拉（业务类型为文本输入，要按码值输入才查得到，页面上显示的却是中文）。
 */
defineOptions({ name: 'LogDocChangeIndex' })

const loading = ref(false)
const tableData = ref<DocChangeLogRow[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  docNo: '',
  versionNo: '',
  changeType: '',
  operatorName: '',
})

/** 变更类型下拉：取值与列表里显示的文案同源（后端 ChangeType 字典） */
const changeTypeOptions = [
  'CREATE_DOC',
  'UPDATE_META',
  'UPLOAD_VERSION',
  'PUBLISH',
  'VOID',
  'ROLLBACK',
  'SUBMIT_APPROVAL',
  'APPROVE',
  'REJECT',
].map((value) => ({ value, label: changeTypeLabel(value) }))

const filterExpanded = ref(false)
const moreActive = computed(() => (query.versionNo ? 1 : 0) + (dateRange.value ? 1 : 0))

onMounted(loadLogs)

async function loadLogs(): Promise<void> {
  loading.value = true
  try {
    const result = await pageDocChangeLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      docNo: query.docNo.trim() || undefined,
      versionNo: query.versionNo.trim() || undefined,
      changeType: query.changeType || undefined,
      operatorName: query.operatorName.trim() || undefined,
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
  query.docNo = ''
  query.versionNo = ''
  query.changeType = ''
  query.operatorName = ''
  dateRange.value = null
  filterExpanded.value = false
  handleSearch()
}
</script>

<template>
  <div class="log-page">
    <el-card shadow="never">
      <FilterLayout
        v-model:expanded="filterExpanded"
        has-more
        :more-active="moreActive"
        @search="handleSearch"
        @reset="handleReset"
      >
        <template #primary>
          <el-form-item label="文档编号">
            <el-input v-model="query.docNo" placeholder="文档编号" clearable />
          </el-form-item>
          <el-form-item label="变更类型">
            <el-select v-model="query.changeType" placeholder="变更类型" clearable>
              <el-option
                v-for="item in changeTypeOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="操作人">
            <el-input v-model="query.operatorName" placeholder="操作人" clearable />
          </el-form-item>
        </template>

        <template #more>
          <el-form-item label="版本号">
            <el-input v-model="query.versionNo" placeholder="版本号" clearable />
          </el-form-item>
          <el-form-item class="filter-extra__wide" label="变更时间">
            <el-date-picker
              v-model="dateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
            />
          </el-form-item>
        </template>
      </FilterLayout>
    </el-card>

    <el-card class="log-page__table" shadow="never">
      <el-table scrollbar-always-on v-loading="loading" :data="tableData" border>
        <el-table-column prop="id" label="日志ID" width="90" />
        <el-table-column label="文档" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.docNo">{{ row.docNo }}　{{ row.docName || '' }}</span>
            <span v-else>文档 #{{ row.documentId }}（已删除）</span>
          </template>
        </el-table-column>
        <el-table-column label="版本号" width="110">
          <template #default="{ row }">{{ row.versionNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="变更类型" width="130">
          <template #default="{ row }">
            <el-tag size="small" type="primary">{{ changeTypeLabel(row.changeType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变更摘要" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ row.changeSummary || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="120">
          <template #default="{ row }">{{ row.operatorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="变更前" width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.beforeJson || '-' }}</template>
        </el-table-column>
        <el-table-column label="变更后" width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.afterJson || '-' }}</template>
        </el-table-column>
        <el-table-column label="变更时间" width="180">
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
