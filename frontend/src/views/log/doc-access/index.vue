<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'

import { pageDocAccessLogs } from '@/api/audit'
import { RESULT_OPTIONS, resultLabel, resultTagType } from '@/constants/audit'
import FilterLayout from '@/components/FilterLayout.vue'
import { docAccessTypeLabel } from '@/constants/document'
import type { DocAccessLogRow } from '@/types/audit'

/**
 * 文档访问日志（需求 M08-004：适用于受控文件、涉密文件、重点图纸的访问追踪）。
 *
 * 列：文档、操作、操作人、IP、时间；另补三列：
 * **版本号、结果、失败原因**——页面"文档"列显示的是文档ID，页面显示编号与名称，
 * 并把失败的访问（无权限、文件不可预览…）也标出来。
 *
 * 这一页按**文档可见性**过滤：看不见的文档，它上面的访问记录也看不见。
 */
defineOptions({ name: 'LogDocAccessIndex' })

const loading = ref(false)
const tableData = ref<DocAccessLogRow[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  docNo: '',
  operatorName: '',
  accessType: null as number | null,
  resultStatus: null as number | null,
})

const accessTypeOptions = [
  { value: 1, label: '查看详情' },
  { value: 2, label: '在线预览' },
  { value: 3, label: '下载原件' },
  { value: 4, label: '下载受控件' },
  { value: 5, label: '查看历史版本' },
] as const

const filterExpanded = ref(false)
const moreActive = computed(() => (query.operatorName ? 1 : 0) + (query.resultStatus !== null ? 1 : 0) + (dateRange.value ? 1 : 0))

onMounted(loadLogs)

async function loadLogs(): Promise<void> {
  loading.value = true
  try {
    const result = await pageDocAccessLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword.trim() || undefined,
      docNo: query.docNo.trim() || undefined,
      operatorName: query.operatorName.trim() || undefined,
      accessType: query.accessType,
      resultStatus: query.resultStatus,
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
  query.keyword = ''
  query.docNo = ''
  query.operatorName = ''
  query.accessType = null
  query.resultStatus = null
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
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" placeholder="关键字" clearable />
          </el-form-item>
          <el-form-item label="文档编号">
            <el-input v-model="query.docNo" placeholder="文档编号" clearable />
          </el-form-item>
          <el-form-item label="操作">
            <el-select v-model="query.accessType" placeholder="操作" clearable>
              <el-option
                v-for="item in accessTypeOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </template>

        <template #more>
          <el-form-item label="操作人">
            <el-input v-model="query.operatorName" placeholder="操作人" clearable />
          </el-form-item>
          <el-form-item label="结果">
            <el-select v-model="query.resultStatus" placeholder="结果" clearable>
              <el-option v-for="item in RESULT_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item class="filter-extra__wide" label="访问时间">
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
        <el-table-column label="文档" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.docNo">{{ row.docNo }}　{{ row.docName || '' }}</span>
            <span v-else>文档 #{{ row.documentId }}（已删除）</span>
          </template>
        </el-table-column>
        <el-table-column label="版本号" width="110">
          <template #default="{ row }">{{ row.versionNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">{{ docAccessTypeLabel(row.accessType) }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="120">
          <template #default="{ row }">{{ row.operatorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="IP" width="140">
          <template #default="{ row }">{{ row.ip || '-' }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90">
          <template #default="{ row }">
            <el-tag :type="resultTagType(row.resultStatus)" size="small">{{ resultLabel(row.resultStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.failReason || '-' }}</template>
        </el-table-column>
        <el-table-column label="时间" width="180">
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
