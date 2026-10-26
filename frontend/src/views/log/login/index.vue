<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'

import { pageLoginLogs } from '@/api/audit'
import FilterLayout from '@/components/FilterLayout.vue'
import { RESULT_OPTIONS, resultLabel, resultTagType } from '@/constants/audit'
import type { LoginLogRow } from '@/types/audit'

/**
 * 登录日志（需求 M08-001）。
 *
 * 列与筛选项：日志ID、用户ID、登录账号、登录结果、失败原因、客户端IP、
 * 客户端、登录时间；筛选是登录账号、客户端IP、登录结果与时间范围
 * （系统的"用户ID"文本筛选没做：用户看的是账号，ID 还要先去用户管理里查，对定位问题没帮助）。
 *
 * 「客户端」由服务端从 User-Agent 解析成"浏览器 / 操作系统"，悬停可看完整 UA。
 * 成功与失败都留痕——"密码错误、账号停用"这类异常登录正是靠失败原因一眼看出来的。
 */
defineOptions({ name: 'LogLoginIndex' })

const loading = ref(false)
const tableData = ref<LoginLogRow[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  username: '',
  ip: '',
  loginResult: null as number | null,
})

const filterExpanded = ref(false)
const moreActive = computed(() => dateRange.value ? 1 : 0)

onMounted(loadLogs)

async function loadLogs(): Promise<void> {
  loading.value = true
  try {
    const result = await pageLoginLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      username: query.username.trim() || undefined,
      ip: query.ip.trim() || undefined,
      loginResult: query.loginResult,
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
  query.username = ''
  query.ip = ''
  query.loginResult = null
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
          <el-form-item label="登录账号">
            <el-input v-model="query.username" placeholder="登录账号" clearable />
          </el-form-item>
          <el-form-item label="客户端IP">
            <el-input v-model="query.ip" placeholder="客户端IP" clearable />
          </el-form-item>
          <el-form-item label="登录结果">
            <el-select v-model="query.loginResult" placeholder="登录结果" clearable>
              <el-option v-for="item in RESULT_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </template>

        <template #more>
          <el-form-item class="filter-extra__wide" label="登录时间">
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
        <el-table-column label="用户ID" width="90">
          <template #default="{ row }">{{ row.userId ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="username" label="登录账号" min-width="130" show-overflow-tooltip />
        <el-table-column label="登录结果" width="100">
          <template #default="{ row }">
            <el-tag :type="resultTagType(row.loginResult)" size="small">{{ resultLabel(row.loginResult) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="失败原因" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.failReason || '-' }}</template>
        </el-table-column>
        <el-table-column label="客户端IP" width="140">
          <template #default="{ row }">{{ row.ip || '-' }}</template>
        </el-table-column>
        <el-table-column label="客户端" width="150">
          <template #default="{ row }">
            <el-tooltip v-if="row.userAgent" :content="row.userAgent" placement="top">
              <span>{{ row.clientText || '-' }}</span>
            </el-tooltip>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="登录时间" width="180">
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
