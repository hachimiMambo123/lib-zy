<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import { getPreviewUrl } from '@/api/file'

/**
 * 在线预览（需求 M09-004）：支持可预览格式在弹窗内直接打开，其余格式给出明确引导。
 *
 * 可预览与否由服务端判定（后缀属于 PDF、图片、纯文本三类）；前端只负责选容器：
 * PDF 与文本用 iframe（浏览器自带阅读器），图片用 img。
 * 预览地址是对象存储的短有效期预签名链接，每次打开都重新获取。
 *
 * 用法（模块五的版本页签共用本组件）：
 *   <FilePreviewDialog v-model="visible" :file-id="fileId" :file-name="fileName" />
 */
defineOptions({ name: 'FilePreviewDialog' })

const IMAGE_EXT = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp']
const TEXT_EXT = ['txt', 'csv', 'log', 'md']

const props = defineProps<{
  modelValue: boolean
  /** 文件ID，为空时不发起请求 */
  fileId: number | null
  /** 弹窗标题里显示的文件名 */
  fileName?: string
}>()

const emit = defineEmits<{ (event: 'update:modelValue', value: boolean): void }>()

const loading = ref(false)
const url = ref('')
const fileExt = ref('')
const sourceFileExt = ref('')
const errorMessage = ref('')

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})

const title = computed(() => (props.fileName ? `在线预览：${props.fileName}` : '在线预览'))

const previewKind = computed(() => {
  if (!url.value) {
    return 'none'
  }
  if (fileExt.value === 'pdf') {
    return 'pdf'
  }
  if (IMAGE_EXT.includes(fileExt.value)) {
    return 'image'
  }
  if (TEXT_EXT.includes(fileExt.value)) {
    return 'text'
  }
  return 'none'
})

watch(
  () => [props.modelValue, props.fileId] as const,
  ([open, fileId]) => {
    if (open && fileId) {
      void load(fileId)
    }
    if (!open) {
      reset()
    }
  },
)

async function load(fileId: number): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  url.value = ''
  fileExt.value = ''
  sourceFileExt.value = extOf(props.fileName ?? '')
  try {
    const info = await getPreviewUrl(fileId)
    url.value = info.url
    fileExt.value = info.previewable ? (extOf(info.originalFileName) || sourceFileExt.value) : ''
  } catch (error) {
    // 不可预览的格式、无预览权限等都由服务端给出原因，这里原样展示
    errorMessage.value = error instanceof Error ? error.message : '获取预览链接失败'
  } finally {
    loading.value = false
  }
}

function extOf(fileName: string): string {
  const dotIndex = fileName.lastIndexOf('.')
  return dotIndex < 0 ? '' : fileName.slice(dotIndex + 1).toLowerCase()
}

function reset(): void {
  url.value = ''
  fileExt.value = ''
  sourceFileExt.value = ''
  errorMessage.value = ''
}
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="900px" top="6vh" destroy-on-close append-to-body>
    <div v-loading="loading" class="file-preview">
      <iframe
        v-if="previewKind === 'pdf' || previewKind === 'text'"
        :src="url"
        class="file-preview__frame"
        title="在线预览"
      ></iframe>
      <img v-else-if="previewKind === 'image'" :src="url" class="file-preview__image" alt="在线预览" />
      <el-empty v-else :description="errorMessage || '该文件类型不支持在线预览，请下载后查看'" />
    </div>
  </el-dialog>
</template>

<style scoped>
.file-preview {
  min-height: 320px;
}

.file-preview__frame {
  width: 100%;
  height: 60vh;
  border: none;
}

.file-preview__image {
  display: block;
  max-width: 100%;
  max-height: 60vh;
  margin: 0 auto;
}
</style>
