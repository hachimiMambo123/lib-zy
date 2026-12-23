<script setup lang="ts">
import { reactive, watch } from 'vue'
import type { ContentRecognition } from '@/types/file'

const props = withDefaults(defineProps<{
  modelValue: boolean
  result: ContentRecognition | null
  categories: Array<{ id: number; label: string }>
  canApply?: boolean
  lockDocNo?: boolean
}>(), { canApply: true, lockDocNo: false })
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void; (e: 'confirm', value: ContentRecognition): void }>()
const form = reactive<ContentRecognition>({ fileId: 0, docName: null, docNo: null, effectiveDate: null, suggestedCategoryId: null, suggestedCategoryName: null, message: '' })
watch(() => props.result, (value) => { if (value) Object.assign(form, value) }, { immediate: true })
</script>

<template>
  <el-dialog :model-value="modelValue" title="内容识别结果" width="560px" @close="emit('update:modelValue', false)">
    <el-alert :title="result?.message || '识别结果仅供参考，请核对后确认。'" type="info" :closable="false" show-icon />
    <el-form label-width="110px" class="recognition-form">
      <el-form-item label="文档名称"><el-input v-model="form.docName" maxlength="255" placeholder="未识别，可手动填写" /></el-form-item>
      <el-form-item label="文档编号"><el-input v-model="form.docNo" maxlength="128" :disabled="lockDocNo" placeholder="未识别，可手动填写" /></el-form-item>
      <el-form-item label="生效日期"><el-date-picker v-model="form.effectiveDate" type="date" value-format="YYYY-MM-DD" placeholder="未识别，可手动填写" /></el-form-item>
      <el-form-item label="建议分类">
        <el-select v-model="form.suggestedCategoryId" clearable filterable placeholder="请选择分类" class="full-width">
          <el-option v-for="item in categories" :key="item.id" :label="item.label" :value="item.id" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">稍后填写</el-button>
      <el-button v-if="canApply" type="primary" @click="emit('confirm', { ...form })">确认并继续</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>.recognition-form { margin-top: 18px }.full-width { width: 100% }</style>
