<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, type UploadFile, type UploadInstance } from 'element-plus'

import { getUploadPolicy, uploadFile } from '@/api/file'
import type { FileObject, UploadPolicy } from '@/types/file'

/**
 * 通用文件上传（需求 M09-001）：拖拽或点击选择文件，上传成功后把文件对象信息抛给父组件。
 *
 * 用法（模块五的「上传初始版本 / 上传新版本 / 替换版本文件」共用本组件）：
 *   <FileUpload @success="handleUploaded" />
 *
 * 校验口径：前端按上传约束先挡一次（后缀、大小），服务端会再校验一次——
 * 前端校验只是让用户少走一个来回，不是权限或规则的判定依据（AGENTS.md 第 7 节）。
 * 约束取不到时（例如没有上传权限导致 403）跳过前端预校验，交给服务端给出准确提示。
 */
defineOptions({ name: 'FileUpload' })

const props = withDefaults(
  defineProps<{
    /** 附加提示文案，显示在上传区下方 */
    tip?: string
    /** 是否禁用（例如父组件正在提交表单） */
    disabled?: boolean
  }>(),
  { tip: '', disabled: false },
)

const emit = defineEmits<{
  /** 上传成功，返回文件对象信息 */
  (event: 'success', file: FileObject): void
  /** 上传失败（含前端预校验不通过），返回可展示的原因 */
  (event: 'error', message: string): void
}>()

const uploadRef = ref<UploadInstance>()
const policy = ref<UploadPolicy | null>(null)
const uploading = ref(false)
const percent = ref(0)

const acceptAttr = computed(() =>
  policy.value?.allowedFileExt.map((ext) => `.${ext}`).join(',') ?? '',
)

const tipText = computed(() => {
  const parts: string[] = []
  if (policy.value) {
    parts.push(`支持 ${policy.value.allowedFileExt.join('、')}`)
    parts.push(`单个文件不超过 ${policy.value.maxUploadSizeMb} MB`)
  }
  if (props.tip) {
    parts.push(props.tip)
  }
  return parts.join('；')
})

onMounted(loadPolicy)

async function loadPolicy(): Promise<void> {
  try {
    policy.value = await getUploadPolicy()
  } catch {
    // 提示由拦截器统一给出；这里跳过前端预校验，由服务端兜底
    policy.value = null
  }
}

function handleFileChange(uploadFile: UploadFile): void {
  if (uploading.value || props.disabled) {
    return
  }
  const raw = uploadFile.raw
  if (!raw) {
    return
  }
  const invalid = validate(raw)
  if (invalid) {
    ElMessage.error(invalid)
    emit('error', invalid)
    reset()
    return
  }
  void doUpload(raw)
}

async function doUpload(raw: File): Promise<void> {
  uploading.value = true
  percent.value = 0
  try {
    const file = await uploadFile(raw, (value) => {
      percent.value = value
    })
    ElMessage.success('文件上传成功')
    emit('success', file)
  } catch (error) {
    // 失败提示由拦截器统一给出，这里只把原因抛给父组件（父组件可能要清理草稿状态）
    emit('error', error instanceof Error ? error.message : '文件上传失败')
  } finally {
    uploading.value = false
    percent.value = 0
    reset()
  }
}

/** 前端预校验：只做"说得清、能立刻反馈"的两条，其余交给服务端 */
function validate(raw: File): string | null {
  if (raw.size <= 0) {
    return '上传的文件为空，请重新选择文件'
  }
  if (!policy.value) {
    return null
  }
  const dotIndex = raw.name.lastIndexOf('.')
  const ext = dotIndex < 0 ? '' : raw.name.slice(dotIndex + 1).toLowerCase()
  if (!ext || !policy.value.allowedFileExt.includes(ext)) {
    return `不支持的文件类型：${ext || '未知'}，允许上传的类型：${policy.value.allowedFileExt.join('、')}`
  }
  if (raw.size > policy.value.maxUploadSizeMb * 1024 * 1024) {
    return `文件大小不能超过 ${policy.value.maxUploadSizeMb} MB`
  }
  return null
}

/** 清空 el-upload 内部的文件列表，否则再选同一个文件不会触发 change */
function reset(): void {
  uploadRef.value?.clearFiles()
}

defineExpose({ uploading })
</script>

<template>
  <div class="file-upload">
    <el-upload
      ref="uploadRef"
      drag
      :accept="acceptAttr || undefined"
      :auto-upload="false"
      :show-file-list="false"
      :disabled="disabled || uploading"
      :on-change="handleFileChange"
    >
      <el-icon class="file-upload__icon"><UploadFilled /></el-icon>
      <div class="file-upload__text">将文件拖到此处，或<em>点击选择文件</em></div>
      <template v-if="tipText" #tip>
        <div class="file-upload__tip">{{ tipText }}</div>
      </template>
    </el-upload>
    <el-progress v-if="uploading" :percentage="percent" :stroke-width="10" class="file-upload__progress" />
  </div>
</template>

<style scoped>
.file-upload__icon {
  font-size: 42px;
  color: var(--el-text-color-placeholder);
}

.file-upload__text {
  font-size: 14px;
  color: var(--el-text-color-regular);
}

.file-upload__text em {
  color: var(--el-color-primary);
  font-style: normal;
}

.file-upload__tip {
  margin-top: 6px;
  font-size: 12px;
  line-height: 18px;
  color: var(--el-text-color-secondary);
}

.file-upload__progress {
  margin-top: 12px;
}
</style>
