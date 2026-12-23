<script setup lang="ts">
import { computed, defineAsyncComponent } from 'vue'
import { useRoute, useRouter } from 'vue-router'
const route = useRoute()
const router = useRouter()
const DocumentQa = defineAsyncComponent(() => import('./qa/index.vue'))
const BusinessQuery = defineAsyncComponent(() => import('./business/index.vue'))
const active = computed<'qa' | 'business'>(() => route.path.endsWith('/business') ? 'business' : 'qa')
function switchMode(mode: 'qa' | 'business'): void {
  const path = mode === 'business' ? '/doc/search/business' : '/doc/search/qa'
  if (route.path !== path) router.replace(path)
}
</script>
<template>
  <div class="smart-search-shell">
    <div class="smart-search-tabs" role="tablist" aria-label="智能检索方式">
      <el-button :type="active === 'qa' ? 'primary' : 'default'" :plain="active !== 'qa'" role="tab" :aria-selected="active === 'qa'" @click="switchMode('qa')">文档问答</el-button>
      <el-button :type="active === 'business' ? 'primary' : 'default'" :plain="active !== 'business'" role="tab" :aria-selected="active === 'business'" @click="switchMode('business')">业务查询</el-button>
    </div>
    <KeepAlive><component :is="active === 'qa' ? DocumentQa : BusinessQuery" /></KeepAlive>
  </div>
</template>
<style scoped>
.smart-search-shell { min-width: 0; }
.smart-search-tabs { display: flex; gap: 10px; padding: 0 0 16px; border-bottom: 1px solid var(--el-border-color-lighter); margin-bottom: 18px; }
</style>
