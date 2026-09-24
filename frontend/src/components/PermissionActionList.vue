<script setup lang="ts">
import { PERMISSION_ACTIONS } from '@/constants/document'

/**
 * 权限动作开关组（七个动作 + 说明文案），分类管理页与权限规则页共用。
 *
 * 文案与默认值取自线上「新增权限规则」抽屉：只有「查看」默认打开。
 * 用 `v-model` 绑定一个长度 7 的 0/1 数组，顺序与 PERMISSION_ACTIONS 一致。
 */
defineOptions({ name: 'PermissionActionList' })

const actions = defineModel<number[]>({ required: true })

function toggle(index: number, value: number): void {
  actions.value = actions.value.map((item, i) => (i === index ? value : item))
}
</script>

<template>
  <div class="action-list">
    <div v-for="(action, index) in PERMISSION_ACTIONS" :key="action.key" class="action-item">
      <div class="action-item__text">
        <div class="action-item__label">{{ action.label }}</div>
        <div class="action-item__desc">{{ action.description }}</div>
      </div>
      <el-switch
        :model-value="actions[index]"
        :active-value="1"
        :inactive-value="0"
        @update:model-value="(value: number) => toggle(index, value)"
      />
    </div>
  </div>
</template>

<style scoped>
.action-list {
  width: 100%;
}

.action-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 6px 0;
  border-bottom: 1px dashed var(--el-border-color-lighter);
}

.action-item:last-child {
  border-bottom: none;
}

.action-item__label {
  font-size: 13px;
}

.action-item__desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
