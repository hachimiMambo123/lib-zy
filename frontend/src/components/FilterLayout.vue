<script setup lang="ts">
import { ArrowDown, ArrowUp } from '@element-plus/icons-vue'

const props = withDefaults(
  defineProps<{
    expanded: boolean
    hasMore?: boolean
    moreActive?: number
    title?: string
  }>(),
  { hasMore: false, moreActive: 0, title: '' },
)

const emit = defineEmits<{
  'update:expanded': [value: boolean]
  search: []
  reset: []
}>()

function handleSearch(): void {
  if (props.expanded) {
    emit('update:expanded', false)
  }
  emit('search')
}

function handleReset(): void {
  if (props.expanded) {
    emit('update:expanded', false)
  }
  emit('reset')
}

function toggleMore(): void {
  emit('update:expanded', !props.expanded)
}
</script>

<template>
  <div class="filter-panel">
    <div v-if="title || $slots.toolbar" class="filter-panel__header">
      <span v-if="title" class="filter-panel__title">{{ title }}</span>
      <div v-if="$slots.toolbar" class="filter-panel__toolbar">
        <slot name="toolbar" />
      </div>
    </div>

    <el-form class="filter-form" @submit.prevent>
      <div class="filter-main">
        <div class="filter-primary">
          <slot name="primary" />
        </div>

        <div class="filter-actions">
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>

          <template v-if="hasMore">
            <span class="filter-actions__divider"></span>
            <button type="button" class="filter-more-trigger" @click="toggleMore">
              {{ expanded ? '收起筛选' : '更多筛选' }}
              <span v-if="moreActive" class="filter-more-trigger__badge">{{ moreActive }}</span>
              <el-icon>
                <ArrowUp v-if="expanded" />
                <ArrowDown v-else />
              </el-icon>
            </button>
          </template>
        </div>
      </div>

      <div v-if="expanded && hasMore" class="filter-extra">
        <slot name="more" />
      </div>
    </el-form>
  </div>
</template>

<style scoped>
.filter-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-bottom: 8px;
  container-type: inline-size;
}

.filter-panel__header {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 16px;
  align-items: center;
  justify-content: space-between;
}

.filter-panel__title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink-900);
}

.filter-panel__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-left: auto;
}

.filter-panel__toolbar :deep(.el-button + .el-button) {
  margin-left: 0;
}

.filter-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
}

.filter-main {
  display: flex;
  flex-wrap: nowrap;
  gap: 12px 16px;
  align-items: flex-end;
  width: 100%;
}

.filter-primary {
  display: flex;
  flex: 0 1 auto;
  flex-wrap: nowrap;
  gap: 12px 16px;
  min-width: 0;
}

.filter-primary :deep(.el-form-item) {
  display: flex;
  flex: 1 1 150px;
  flex-direction: column;
  align-items: stretch;
  min-width: 130px;
  max-width: 200px;
  margin: 0;
}

.filter-primary :deep(.el-form-item__label) {
  justify-content: flex-start;
  width: auto !important;
  height: auto;
  padding: 0 0 5px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--ink-500);
}

.filter-primary :deep(.el-form-item__content) {
  display: flex;
  flex: 1;
  align-items: center;
  min-width: 0;
  margin-left: 0 !important;
}

.filter-primary :deep(.el-input),
.filter-primary :deep(.el-select),
.filter-primary :deep(.el-date-editor) {
  width: 100% !important;
  min-width: 0;
}

.filter-actions {
  display: flex;
  flex: 0 0 auto;
  gap: 8px;
  align-items: center;
  margin-left: 0;
}

.filter-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.filter-actions__divider {
  width: 1px;
  height: 18px;
  margin: 0 2px;
  background: var(--line-strong);
}

.filter-more-trigger {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  height: 34px;
  padding: 0 8px;
  font-family: var(--font-sans);
  font-size: 13px;
  color: var(--ink-500);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 7px;
}

.filter-more-trigger:hover {
  color: var(--accent-600);
  background: var(--accent-100);
}

.filter-more-trigger:focus-visible {
  outline: 2px solid var(--accent-200);
  outline-offset: 2px;
}

.filter-more-trigger__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 16px;
  height: 16px;
  padding: 0 5px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: #ffffff;
  background: var(--accent-500);
  border-radius: 999px;
}

.filter-extra {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
  width: 100%;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
}

.filter-extra :deep(.el-form-item) {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  min-width: 0;
  max-width: 320px;
  margin: 0;
}

.filter-extra :deep(.el-form-item__label) {
  justify-content: flex-start;
  width: auto !important;
  height: auto;
  padding: 0 0 5px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--ink-500);
}

.filter-extra :deep(.el-form-item__content) {
  display: flex;
  align-items: center;
  min-width: 0;
  margin-left: 0 !important;
}

.filter-extra :deep(.el-input),
.filter-extra :deep(.el-select),
.filter-extra :deep(.el-date-editor) {
  width: 100% !important;
  min-width: 0;
}

.filter-extra :deep(.filter-extra__wide) {
  grid-column: span 2;
  max-width: none;
}

/* 以筛选区自身宽度决定布局，窄面板不会被窗口宽度误判 */
@container (max-width: 670px) {
  .filter-main {
    flex-wrap: wrap;
  }

  .filter-primary {
    flex: 1 0 100%;
    flex-wrap: wrap;
  }

  .filter-actions {
    width: 100%;
    justify-content: flex-end;
    margin-left: 0;
  }

  .filter-primary :deep(.el-form-item) {
    flex-basis: calc(50% - 8px);
    max-width: none;
  }
}

@container (max-width: 420px) {
  .filter-primary :deep(.el-form-item) {
    flex-basis: 100%;
    min-width: 0;
  }

  .filter-extra {
    grid-template-columns: 1fr;
  }

  .filter-extra :deep(.filter-extra__wide) {
    grid-column: auto;
  }
}
</style>
