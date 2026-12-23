<script setup lang="ts">
import { ref, onDeactivated } from 'vue'
import { useRouter } from 'vue-router'
import { queryDocumentSearch } from '@/api/search'
import type { SearchResult } from '@/types/search'

defineOptions({ name: 'DocSearchQaIndex' })
const router = useRouter()
const question = ref('')
const loading = ref(false)
const result = ref<SearchResult | null>(null)
const error = ref('')
let generation = 0
// 页面离开后清除正文和问答，避免 keep-alive 保留业务内容。
onDeactivated(() => { generation++; question.value = ''; result.value = null; error.value = ''; loading.value = false })
async function search(): Promise<void> {
  if (loading.value || !question.value.trim()) return
  const requestGeneration = ++generation
  loading.value = true
  result.value = null
  error.value = ''
  try {
    const data = await queryDocumentSearch(question.value.trim())
    if (requestGeneration === generation) result.value = data
  } catch {
    if (requestGeneration === generation) error.value = '检索未完成，请检查功能是否启用或稍后重试。'
  } finally {
    if (requestGeneration === generation) loading.value = false
  }
}
function locationLabel(value: string): string {
  return value.replaceAll('page:', '页 ').replaceAll('paragraph:', '段落 ').replaceAll('line:', '行 ')
}
</script>

<template>
  <div class="search-page">
    <header class="page-heading">
      <div><h1>文档问答</h1><p>查文件正文，回答会附带可核对的文档来源。</p></div>
      <span class="scope-label">按我的文档权限检索</span>
    </header>
    <div class="search-columns">
      <section class="source-panel" aria-label="提问与检索来源">
        <el-card shadow="never" class="question-card">
          <label for="document-question" class="panel-title">想了解文档中的什么内容？</label>
          <el-input id="document-question" v-model="question" type="textarea" :rows="4" :maxlength="1000"
            show-word-limit placeholder="例如：设备点检有哪些要求？" :disabled="loading" @keydown.ctrl.enter.prevent="search" />
          <div class="query-actions"><span>仅本次问答，不保存历史</span>
            <el-button type="primary" :loading="loading" :disabled="!question.trim() || loading" @click="search">检索并提问</el-button>
          </div>
        </el-card>
        <div class="source-heading"><h2>相关片段</h2><span v-if="result">{{ result.sources.length }} 处来源</span></div>
        <el-alert v-if="result?.retrievalMode === 'KEYWORD'" title="语义检索暂不可用，当前展示关键词检索结果。" type="warning" :closable="false" />
        <el-skeleton v-if="loading" :rows="6" animated class="loading-block" />
        <article v-for="source in result?.sources" :key="source.chunkId" class="source-card">
          <div class="source-meta"><span class="citation">{{ source.citationId }}</span><span>{{ source.documentNo }} · {{ source.versionNo }}</span></div>
          <h3>{{ source.documentName }}</h3>
          <p class="snippet">{{ source.snippet }}</p>
          <footer><span>{{ locationLabel(source.locator) }}</span>
            <el-button link type="primary" @click="router.push(`/doc/document-detail/${source.documentId}`)">查看文档</el-button>
          </footer>
        </article>
        <el-empty v-if="!loading && !result?.sources.length" :description="result ? '未找到可用来源' : '输入问题后展示相关文档片段'" :image-size="70" />
      </section>
      <section class="answer-panel" aria-label="文档回答" aria-live="polite" :aria-busy="loading">
        <div class="answer-heading"><h2>文档回答</h2><el-tag v-if="result?.answerAvailable" type="success" effect="plain">附来源引用</el-tag></div>
        <el-skeleton v-if="loading" :rows="8" animated />
        <el-alert v-else-if="error" :title="error" type="error" :closable="false" />
        <template v-else-if="result">
          <el-alert v-if="result.message" :title="result.message" type="info" :closable="false" />
          <p v-if="result.answerAvailable" class="answer-text">{{ result.answer }}</p>
          <div v-if="result.answerAvailable" class="answer-references">
            <h3>核对引用来源</h3>
            <el-button v-for="source in result.sources" :key="source.citationId" link type="primary"
              @click="router.push(`/doc/document-detail/${source.documentId}`)">
              [{{ source.citationId }}] {{ source.documentName }} · {{ locationLabel(source.locator) }}
            </el-button>
          </div>
        </template>
        <div v-else class="answer-idle"><el-icon :size="32"><Document /></el-icon><h3>让回答有据可查</h3><p>回答会引用左侧文档片段。依据不足时会明确提示，请结合原文核实后使用。</p></div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.search-page { color: var(--el-text-color-primary); }
.page-heading { display:flex; justify-content:space-between; align-items:center; gap:16px; margin-bottom:22px; }
h1 { font-size:24px; margin:0 0 8px; font-weight:650; }
.page-heading p { margin:0; color:var(--el-text-color-secondary); font-size:14px; }
.scope-label { font-size:12px; color:var(--el-color-primary); padding:7px 12px; background:var(--el-color-primary-light-9); border-radius:4px; white-space:nowrap; }
.search-columns { display:grid; grid-template-columns:minmax(0, 1fr) minmax(0, 1.1fr); gap:22px; align-items:start; }
.source-panel { min-width:0; display:flex; flex-direction:column; gap:14px; }
.panel-title { display:block; font-size:15px; font-weight:600; margin-bottom:14px; }
.query-actions { display:flex; align-items:center; justify-content:space-between; gap:12px; margin-top:16px; }
.query-actions span, .source-heading span { font-size:12px; color:var(--el-text-color-secondary); }
.source-heading, .answer-heading { display:flex; align-items:center; justify-content:space-between; gap:12px; }
h2 { font-size:17px; margin:0; font-weight:600; }
.source-heading { margin-top:8px; }
.source-card { padding:18px 20px; border:1px solid var(--el-border-color-lighter); border-radius:6px; background:var(--el-bg-color); }
.source-meta { display:flex; gap:10px; align-items:center; color:var(--el-text-color-secondary); font-size:12px; }
.citation { font-family:ui-monospace,monospace; background:var(--el-color-primary-light-9); color:var(--el-color-primary); padding:3px 6px; border-radius:3px; }
h3 { font-size:15px; margin:12px 0; }
.snippet { font-size:14px; line-height:1.8; margin:0; white-space:pre-wrap; overflow-wrap:anywhere; }
.source-card footer { display:flex; align-items:center; justify-content:space-between; border-top:1px solid var(--el-border-color-extra-light); margin-top:14px; padding-top:10px; font-size:12px; color:var(--el-text-color-secondary); }
.answer-panel { min-height:530px; padding:26px; background:var(--el-bg-color); border:1px solid var(--el-border-color-lighter); border-top:3px solid var(--el-color-primary); border-radius:6px; min-width:0; }
.answer-heading { margin-bottom:26px; }
.answer-idle { max-width:310px; margin:100px auto; text-align:center; color:var(--el-text-color-secondary); }
.answer-idle p { font-size:14px; line-height:1.9; }
.answer-text { white-space:pre-wrap; overflow-wrap:anywhere; font-size:15px; line-height:2; }
.answer-references { margin-top:30px; padding-top:8px; border-top:1px solid var(--el-border-color-lighter); display:flex; align-items:flex-start; flex-direction:column; gap:8px; }
.answer-references .el-button { margin-left:0; white-space:normal; text-align:left; height:auto; line-height:1.8; }
.loading-block { padding:20px; }
@media(max-width:1000px) { .search-columns { grid-template-columns:1fr; } .answer-panel { min-height:300px; } .answer-idle { margin:45px auto; } }
@media(max-width:600px) { .page-heading { align-items:flex-start; flex-direction:column; } .answer-panel { padding:18px; } .query-actions { align-items:flex-start; flex-direction:column; } }
</style>
