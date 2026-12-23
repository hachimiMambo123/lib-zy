<script setup lang="ts">
import { computed, onActivated, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'

import { aiReviewWorkflowTask, approveWorkflowTask, getWorkflowTask, pageWorkflowTasks, rejectWorkflowTask } from '@/api/workflow'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import FilterLayout from '@/components/FilterLayout.vue'
import {
  WORKFLOW_TASK_STATUS_OPTIONS,
  approvalProviderLabel,
  workflowTaskStatusLabel,
  workflowTaskStatusTagType,
} from '@/constants/workflow'
import type { AiReviewResult, WorkflowTaskDetail, WorkflowTaskRow } from '@/types/workflow'

/**
 * 审批任务（需求 M07-001 ~ M07-004）。
 *
 * 页面结构：
 *   - 筛选：一个输入框同时匹配业务单号 / 业务标题 / 文档名称、任务状态下拉、业务类型文本；
 *   - 顶部右侧：刷新（重新拉一次列表，M07-003 的"任务刷新"）；
 *   - 列表列：序号、业务单号、业务标题、文档名称、版本号、发起人、审核提供方、任务状态、
 *     分配时间、完成时间（+ 操作）；
 *   - 行操作只有一个「详情」，打开「审核任务详情」弹窗；
 *   - 弹窗四个分区：任务信息、文档版本信息、附件、审核操作。
 *
 * 谁能看到哪些任务由服务端决定（我发起的 / 我处理过的 / 轮到我处理的 + 部门数据范围），
 * 处理按钮由弹窗接口返回的 `canApprove` 控制：前端只负责显隐，服务端会再校验一次。
 * 驳回必须填写审批意见，前端先拦一道，服务端同样强制。
 */
defineOptions({ name: 'WorkflowTaskIndex' })

const loading = ref(false)
const route = useRoute()
const router = useRouter()
const tableData = ref<WorkflowTaskRow[]>([])
const total = ref(0)
const query = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  taskStatus: null as number | null,
  businessType: '',
  /** 排序列与方向：空表示按服务端默认的"分配时间倒序" */
  sortField: '',
  sortOrder: '',
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const submitting = ref(false)
const detail = ref<WorkflowTaskDetail | null>(null)
const opinion = ref('')
const aiReviewLoading = ref(false)
const aiReviewResult = ref<AiReviewResult | null>(null)
const aiReviewError = ref('')

const previewVisible = ref(false)
const previewFileId = ref<number | null>(null)
const previewFileName = ref('')

/** 弹窗标题里的业务标题（打开时先用列表行数据，详情回来后以详情为准） */
const detailTitle = computed(() => detail.value?.businessTitle ?? '')

onActivated(loadTasks)

watch(() => route.query.taskId, (rawId) => {
  if (route.path !== '/workflow/tasks') return
  const taskId = Number(rawId)
  if (!Number.isSafeInteger(taskId) || taskId <= 0) return
  void openDetail({ id: taskId })
  const query = { ...route.query }
  delete query.taskId
  void router.replace({ path: route.path, query })
}, { immediate: true })

async function loadTasks(): Promise<void> {
  loading.value = true
  try {
    const result = await pageWorkflowTasks({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword.trim() || undefined,
      taskStatus: query.taskStatus,
      businessType: query.businessType.trim() || undefined,
      sortField: query.sortField || undefined,
      sortOrder: query.sortOrder || undefined,
    })
    tableData.value = result.records
    total.value = result.total
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

/**
 * 列排序：只有业务单号、分配时间、完成时间三列配了 sortable（保持一致）。
 * Element Plus 的点击循环是 升序 → 降序 → 取消；取消时 order 为 null，
 * 此时两个参数都要清掉（只清 sortField 会留下一个"界面无排序、请求却带降序"的错位状态）。
 */
function handleSortChange({ prop, order }: { prop: string; order: string | null }): void {
  query.sortField = order ? prop : ''
  query.sortOrder = order ? (order === 'ascending' ? 'asc' : 'desc') : ''
  query.pageNum = 1
  void loadTasks()
}

function handleSearch(): void {
  query.pageNum = 1
  void loadTasks()
}

function handleReset(): void {
  query.keyword = ''
  query.taskStatus = null
  query.businessType = ''
  query.sortField = ''
  query.sortOrder = ''
  handleSearch()
}

/* ------------------------------ 详情与处理 ------------------------------ */

async function openDetail(row: Pick<WorkflowTaskRow, 'id'>): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  opinion.value = ''
  aiReviewResult.value = null
  aiReviewError.value = ''
  try {
    detail.value = await getWorkflowTask(row.id)
    opinion.value = detail.value.commentText ?? ''
  } catch {
    // 提示由 axios 拦截器统一处理；取不到详情时弹窗保持空态
  } finally {
    detailLoading.value = false
  }
}

async function handleApprove(): Promise<void> {
  if (!detail.value) {
    return
  }
  submitting.value = true
  try {
    await approveWorkflowTask(detail.value.id, { comment: opinion.value.trim() || undefined })
    ElMessage.success('审批通过')
    detailVisible.value = false
    await loadTasks()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleReject(): Promise<void> {
  if (!detail.value) {
    return
  }
  if (!opinion.value.trim()) {
    ElMessage.warning('驳回必须填写审批意见')
    return
  }
  submitting.value = true
  try {
    await rejectWorkflowTask(detail.value.id, { comment: opinion.value.trim() })
    ElMessage.success('已驳回')
    detailVisible.value = false
    await loadTasks()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleAiReview(): Promise<void> {
  if (!detail.value?.canAiReview || !detail.value.aiReviewEnabled || aiReviewLoading.value) return
  aiReviewLoading.value = true
  aiReviewResult.value = null
  aiReviewError.value = ''
  try {
    aiReviewResult.value = await aiReviewWorkflowTask(detail.value.id)
  } catch (error) {
    aiReviewError.value = error instanceof Error ? error.message : '生成审核辅助失败，请稍后重试'
  } finally {
    aiReviewLoading.value = false
  }
}

function openPreview(): void {
  if (!detail.value?.fileId) {
    ElMessage.warning('该版本还没有文件')
    return
  }
  previewFileId.value = detail.value.fileId
  previewFileName.value = detail.value.fileName ?? ''
  previewVisible.value = true
}

async function handleDownload(): Promise<void> {
  if (!detail.value?.fileId) {
    ElMessage.warning('该版本还没有文件')
    return
  }
  const { getDownloadUrl } = await import('@/api/file')
  const info = await getDownloadUrl(detail.value.fileId)
  window.open(info.url, '_blank')
}

/** 附件大小展示（既定口径：后缀 + 大小，如 "DOCX 1.7 MB"） */
function formatFileSize(size: number | null): string {
  if (!size || size <= 0) {
    return '未知大小'
  }
  if (size < 1024) {
    return `${size} B`
  }
  if (size < 1024 * 1024) {
    return `${(size / 1024).toFixed(1)} KB`
  }
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}
</script>

<template>
  <div class="task-page">
    <el-card shadow="never">
      <FilterLayout title="任务列表" :expanded="false" @search="handleSearch" @reset="handleReset">
        <template #toolbar>
          <el-button @click="loadTasks">刷新</el-button>
        </template>

        <template #primary>
          <el-form-item label="业务单号">
            <el-input
              v-model="query.keyword"
              placeholder="单号/标题/文档名"
              clearable
            />
          </el-form-item>
          <el-form-item label="任务状态">
            <el-select v-model="query.taskStatus" placeholder="任务状态" clearable>
              <el-option
                v-for="item in WORKFLOW_TASK_STATUS_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="业务类型">
            <el-input v-model="query.businessType" placeholder="业务类型" clearable />
          </el-form-item>
        </template>
      </FilterLayout>

    </el-card>

    <el-card class="task-page__table" shadow="never">
      <el-table scrollbar-always-on v-loading="loading" :data="tableData" border @sort-change="handleSortChange">
        <el-table-column type="index" label="序号" width="70" />
        <el-table-column prop="businessNo" label="业务单号" min-width="130" show-overflow-tooltip sortable="custom" />
        <el-table-column prop="businessTitle" label="业务标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="docName" label="文档名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="versionNo" label="版本号" width="100" />
        <el-table-column label="发起人" width="110">
          <template #default="{ row }">{{ row.starterName || '-' }}</template>
        </el-table-column>
        <el-table-column label="审核提供方" width="110">
          <template #default="{ row }">{{ approvalProviderLabel(row.providerType) }}</template>
        </el-table-column>
        <el-table-column label="任务状态" width="100">
          <template #default="{ row }">
            <el-tag :type="workflowTaskStatusTagType(row.taskStatus)" size="small">
              {{ workflowTaskStatusLabel(row.taskStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="assignedAt" label="分配时间" width="170" sortable="custom">
          <template #default="{ row }">{{ row.assignedAt || '-' }}</template>
        </el-table-column>
        <el-table-column prop="finishedAt" label="完成时间" width="170" sortable="custom">
          <template #default="{ row }">{{ row.finishedAt || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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
        @current-change="loadTasks"
        @size-change="handleSearch"
      />
    </el-card>

    <el-dialog
      v-model="detailVisible"
      :title="detailTitle ? `审核任务详情（${detailTitle}）` : '审核任务详情'"
      width="760px"
      destroy-on-close
    >
      <div v-loading="detailLoading" class="task-detail">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="业务单号">{{ detail.businessNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="业务标题">{{ detail.businessTitle }}</el-descriptions-item>
            <el-descriptions-item label="业务类型">{{ detail.businessType }}</el-descriptions-item>
            <el-descriptions-item label="审核提供方">
              {{ approvalProviderLabel(detail.providerType) }}
            </el-descriptions-item>
            <el-descriptions-item label="发起人">{{ detail.starterName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="任务状态">
              <el-tag :type="workflowTaskStatusTagType(detail.taskStatus)" size="small">
                {{ workflowTaskStatusLabel(detail.taskStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="申请说明" :span="2">
              {{ detail.applyReason || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="分配时间">{{ detail.assignedAt || '-' }}</el-descriptions-item>
            <el-descriptions-item label="完成时间">{{ detail.finishedAt || '-' }}</el-descriptions-item>
          </el-descriptions>

          <el-divider content-position="left">文档版本信息</el-divider>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="文档编号">{{ detail.docNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="文档名称">{{ detail.docName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="版本号">{{ detail.versionNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="分类">{{ detail.categoryName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="负责人">{{ detail.ownerName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="部门">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="变更说明" :span="2">
              {{ detail.changeSummary || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-divider content-position="left">附件</el-divider>
          <div v-if="detail.fileId" class="attachment">
            <div>
              <div class="attachment__name">{{ detail.fileName || '未命名文件' }}</div>
              <div class="attachment__meta">
                {{ (detail.fileExt || '').toUpperCase() }} {{ formatFileSize(detail.fileSize) }}
              </div>
            </div>
            <div>
              <el-button link type="primary" @click="openPreview">预览</el-button>
              <el-button link type="primary" @click="handleDownload">下载</el-button>
            </div>
          </div>
          <el-empty v-else description="该版本还没有文件" :image-size="60" />

          <template v-if="detail.canAiReview">
            <el-divider content-position="left">审批辅助</el-divider>
            <el-button type="primary" :disabled="!detail.aiReviewEnabled" :loading="aiReviewLoading" @click="handleAiReview">
              生成审核辅助
            </el-button>
            <el-alert
              v-if="!detail.aiReviewEnabled"
              class="ai-review-error"
              type="info"
              :closable="false"
              title="当前环境尚未启用或配置审批辅助服务；启用后可分析演示文档。"
            />
            <el-alert v-if="aiReviewError" class="ai-review-error" type="error" :closable="false" :title="aiReviewError" />
            <div v-if="aiReviewResult" class="ai-review-result">
              <div class="ai-review-result__title">摘要</div>
              <p>{{ aiReviewResult.summary }}</p>
              <div class="ai-review-result__title">核查提示</div>
              <el-empty v-if="!aiReviewResult.hints.length" description="暂无有原文依据的核查提示" :image-size="48" />
              <div v-for="(hint, index) in aiReviewResult.hints" :key="`${hint.location}-${index}`" class="ai-review-hint">
                <div>{{ hint.text }}</div>
                <blockquote>“{{ hint.evidence }}”</blockquote>
                <small>来源：{{ hint.location }}</small>
              </div>
              <el-text type="info" size="small">内容由模型生成，仅供参考，请结合原文独立判断。</el-text>
            </div>
          </template>

          <el-divider content-position="left">审核操作</el-divider>
          <div class="opinion">
            <div class="opinion__label">审核意见</div>
            <el-input
              v-model="opinion"
              type="textarea"
              :rows="3"
              maxlength="1000"
              show-word-limit
              :disabled="!detail.canApprove"
              :placeholder="detail.canApprove ? '通过时可不填；驳回时必须填写驳回原因' : ''"
            />
          </div>
        </template>
        <el-empty v-else-if="!detailLoading" description="没有取到任务详情" />
      </div>

      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <template v-if="detail?.canApprove">
          <el-button type="danger" :loading="submitting" @click="handleReject">驳回</el-button>
          <el-button type="primary" :loading="submitting" @click="handleApprove">通过</el-button>
        </template>
      </template>
    </el-dialog>

    <FilePreviewDialog v-model="previewVisible" :file-id="previewFileId" :file-name="previewFileName" />
  </div>
</template>

<style scoped>
.task-page {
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

/* 筛选项换行时留出行间距：inline 表单项本身只靠 margin-bottom 撑行距，改成 flex + row-gap
   后最后一行不会多出空档，查询/重置也不会顶在上一行控件下面（窗口窄时会出现换行） */
.filter-bar :deep(.el-form) {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  row-gap: 12px;
}

.filter-bar :deep(.el-form-item) {
  margin-bottom: 0;
}

.pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.task-detail {
  min-height: 120px;
}

.attachment {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 12px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.attachment__name {
  font-size: 14px;
}

.attachment__meta {
  margin-top: 2px;
  color: #909399;
  font-size: 12px;
}

.ai-review-error,
.ai-review-result {
  margin-top: 12px;
}

.ai-review-result {
  padding: 12px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  white-space: pre-wrap;
}

.ai-review-result__title {
  margin: 8px 0;
  font-weight: 600;
}

.ai-review-hint {
  margin: 10px 0;
  padding: 10px;
  background: #f7f8fa;
  border-radius: 4px;
}

.ai-review-hint blockquote {
  margin: 6px 0;
  color: #606266;
}

.ai-review-hint small {
  color: #909399;
}

.opinion__label {
  margin-bottom: 6px;
  font-size: 13px;
  color: #606266;
}
</style>
