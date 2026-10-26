<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowRight, Lock, User } from '@element-plus/icons-vue'

import { HOME_PATH } from '@/router'
import { useUserStore } from '@/stores/user'

/** 登录页：账号密码登录，成功后回到原目标页或首页。 */
const appTitle = import.meta.env.VITE_APP_TITLE
const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const submitting = ref(false)
const form = reactive({ username: '', password: '' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function handleLogin(): Promise<void> {
  if (!formRef.value || submitting.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }

  submitting.value = true
  try {
    await userStore.login({ username: form.username.trim(), password: form.password })
    ElMessage.success('登入成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect || HOME_PATH)
  } catch {
    // 失败提示由请求拦截器统一给出
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="login-brand">
      <div class="login-brand__top">
        <div class="login-brand__mark">图</div>
        <div class="login-brand__name">
          <strong>{{ appTitle }}</strong>
          <span>DOCUMENT CONTROL PLATFORM</span>
        </div>
      </div>

      <div class="login-brand__copy">
        <p class="login-brand__eyebrow">ARCHIVE · VERSION · APPROVAL · AUDIT</p>
        <h1>
          让图纸与文件<br />
          <em>都有迹可循。</em>
        </h1>
        <p class="login-brand__desc">
          从分类归档、版本流转到审批与审计，把散落在部门与个人电脑里的技术资料，
          收拢成一套可查、可控、可追溯的企业知识资产。
        </p>

        <ul class="login-brand__features">
          <li>
            <span class="login-brand__index">01</span>
            <div>
              <strong>统一台账</strong>
              <p>分类、图号、版本与负责人一处维护。</p>
            </div>
          </li>
          <li>
            <span class="login-brand__index">02</span>
            <div>
              <strong>版本受控</strong>
              <p>发布、回滚与审批留痕，历史版本随时可查。</p>
            </div>
          </li>
          <li>
            <span class="login-brand__index">03</span>
            <div>
              <strong>权限到人</strong>
              <p>部门数据范围与文档级权限规则双重把关。</p>
            </div>
          </li>
        </ul>
      </div>

      <div class="login-brand__art" aria-hidden="true">
        <div class="archive-sheet archive-sheet--back"></div>
        <div class="archive-sheet archive-sheet--mid"></div>
        <div class="archive-sheet archive-sheet--front">
          <div class="archive-sheet__head">
            <span>DOC / 2026</span>
            <span class="archive-sheet__stamp">受控</span>
          </div>
          <div class="archive-sheet__title">产品图纸<br />归档记录</div>
          <div class="archive-sheet__line is-wide"></div>
          <div class="archive-sheet__line"></div>
          <div class="archive-sheet__line is-short"></div>
          <div class="archive-sheet__meta">
            <span>版本 2.1</span>
            <span>已发布</span>
          </div>
        </div>
        <div class="archive-seal">图<small>归档</small></div>
      </div>

      <p class="login-brand__foot">企业技术资料 · 文档全生命周期管理</p>
    </section>

    <section class="login-panel">
      <div class="login-form">
        <header class="login-form__head">
          <span class="login-form__overline">WELCOME BACK</span>
          <h2>登入工作台</h2>
          <p>使用企业账号继续访问文档中心</p>
        </header>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @keyup.enter="handleLogin"
        >
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" placeholder="请输入企业账号" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入登录密码"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>
          <el-button
            type="primary"
            class="login-form__submit"
            :loading="submitting"
            @click="handleLogin"
          >
            登入
            <el-icon class="login-form__arrow"><ArrowRight /></el-icon>
          </el-button>
        </el-form>

        <div class="login-form__foot">
          <span>安全会话 · 120 分钟</span>
          <span class="login-form__version">V 1.0</span>
        </div>
      </div>

      <p class="login-panel__copyright">© 2026 {{ appTitle }}</p>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  display: grid;
  grid-template-columns: minmax(0, 1.12fr) minmax(440px, 0.88fr);
  height: 100%;
  min-height: 640px;
  background: var(--paper-100);
}

.login-brand {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 42px 56px 32px;
  overflow: hidden;
  color: #f8f1e6;
  background:
    radial-gradient(circle at 84% 12%, rgb(188 98 64 / 24%), transparent 34%),
    radial-gradient(circle at 12% 88%, rgb(56 100 84 / 40%), transparent 38%),
    linear-gradient(145deg, #17241f 0%, #1e3129 56%, #243b31 100%);
}

.login-brand::before {
  position: absolute;
  inset: 0;
  content: '';
  background-image:
    linear-gradient(rgb(255 255 255 / 3%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(255 255 255 / 3%) 1px, transparent 1px);
  background-size: 64px 64px;
  mask-image: linear-gradient(180deg, transparent, #000 35%, #000 72%, transparent);
}

.login-brand::after {
  position: absolute;
  top: 0;
  left: 56px;
  width: 46px;
  height: 3px;
  content: '';
  background: var(--accent-500);
}

.login-brand__top,
.login-brand__copy,
.login-brand__foot {
  position: relative;
  z-index: 1;
}

.login-brand__top {
  display: flex;
  gap: 12px;
  align-items: center;
}

.login-brand__mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 700;
  color: var(--ink-950);
  background: #f8f1e6;
  border-radius: 10px;
}

.login-brand__name {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.login-brand__name strong {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.06em;
}

.login-brand__name span {
  margin-top: 2px;
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0.18em;
  color: rgb(248 241 230 / 45%);
}

.login-brand__copy {
  max-width: 610px;
  margin-top: auto;
  padding: 46px 0 28px;
}

.login-brand__eyebrow {
  margin: 0 0 18px;
  font-family: var(--font-mono);
  font-size: 10px;
  letter-spacing: 0.18em;
  color: var(--accent-200);
}

.login-brand h1 {
  margin: 0;
  font-size: clamp(38px, 4.2vw, 58px);
  font-weight: 600;
  line-height: 1.24;
  letter-spacing: 0.02em;
}

.login-brand h1 em {
  font-family: var(--font-display);
  font-style: normal;
  color: #e7c9a8;
}

.login-brand__desc {
  max-width: 56%;
  margin: 22px 0 0;
  font-size: 13.5px;
  line-height: 1.9;
  color: rgb(248 241 230 / 66%);
}

.login-brand__features {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
  max-width: 610px;
  margin: 38px 0 0;
  padding: 0;
  list-style: none;
}

.login-brand__features li {
  display: flex;
  gap: 10px;
  padding-top: 13px;
  border-top: 1px solid rgb(248 241 230 / 14%);
}

.login-brand__index {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--accent-200);
}

.login-brand__features strong {
  display: block;
  margin-bottom: 4px;
  font-size: 13px;
  font-weight: 600;
}

.login-brand__features p {
  margin: 0;
  font-size: 11px;
  line-height: 1.6;
  color: rgb(248 241 230 / 48%);
}

.login-brand__art {
  position: absolute;
  top: 118px;
  right: 3%;
  z-index: 1;
  width: 270px;
  height: 320px;
  pointer-events: none;
  opacity: 0.92;
  transform: rotate(-5deg);
}

.archive-sheet {
  position: absolute;
  width: 210px;
  height: 278px;
  border-radius: 6px;
}

.archive-sheet--back {
  top: 18px;
  left: 34px;
  background: #d9cbb7;
  transform: rotate(10deg);
}

.archive-sheet--mid {
  top: 10px;
  left: 24px;
  background: #f0e6d6;
  transform: rotate(4deg);
}

.archive-sheet--front {
  top: 0;
  left: 12px;
  padding: 22px 20px;
  background: #fbf6ec;
  box-shadow: 0 22px 40px -24px rgb(0 0 0 / 50%);
}

.archive-sheet__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-family: var(--font-mono);
  font-size: 7px;
  letter-spacing: 0.12em;
  color: #8e7d68;
}

.archive-sheet__stamp {
  padding: 2px 6px;
  font-family: var(--font-sans);
  font-size: 9px;
  color: var(--accent-600);
  border: 1px solid var(--accent-500);
  border-radius: 2px;
  transform: rotate(-6deg);
}

.archive-sheet__title {
  margin: 26px 0 24px;
  font-family: var(--font-display);
  font-size: 27px;
  font-weight: 600;
  line-height: 1.35;
  color: var(--ink-900);
}

.archive-sheet__line {
  width: 76%;
  height: 5px;
  margin-bottom: 8px;
  background: #e4d8c6;
  border-radius: 3px;
}

.archive-sheet__line.is-wide {
  width: 100%;
}

.archive-sheet__line.is-short {
  width: 48%;
}

.archive-sheet__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 32px;
  padding-top: 14px;
  font-size: 9px;
  color: #8e7d68;
  border-top: 1px solid #e4d8c6;
}

.archive-seal {
  position: absolute;
  right: 0;
  bottom: 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  font-family: var(--font-display);
  font-size: 22px;
  font-weight: 700;
  line-height: 1;
  color: #f8f1e6;
  background: var(--accent-600);
  border: 2px solid rgb(248 241 230 / 22%);
  border-radius: 50%;
  transform: rotate(8deg);
  box-shadow: 0 14px 28px -16px rgb(0 0 0 / 55%);
}

.archive-seal small {
  margin-top: 4px;
  font-family: var(--font-sans);
  font-size: 7px;
  font-weight: 400;
  letter-spacing: 0.16em;
}

.login-brand__foot {
  margin: auto 0 0;
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.12em;
  color: rgb(248 241 230 / 32%);
}

.login-panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px;
  background:
    radial-gradient(circle at 50% 0%, rgb(188 98 64 / 6%), transparent 32%),
    var(--paper-100);
}

.login-form {
  width: min(100%, 400px);
  padding: 38px 38px 30px;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-radius: var(--radius-xl);
  box-shadow: 0 30px 80px -52px rgb(23 36 31 / 55%);
}

.login-form__head {
  margin-bottom: 28px;
}

.login-form__overline {
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.18em;
  color: var(--accent-600);
}

.login-form__head h2 {
  margin: 8px 0 4px;
  font-size: 27px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--ink-950);
}

.login-form__head p {
  margin: 0;
  font-size: 12.5px;
  color: var(--ink-400);
}

.login-form :deep(.el-form-item__label) {
  padding-bottom: 5px;
  font-size: 12px;
  font-weight: 500;
  color: var(--ink-600);
}

.login-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 44px;
  padding: 1px 13px;
  background: #fffefa;
}

.login-form__submit {
  width: 100%;
  height: 46px;
  margin-top: 4px;
  font-size: 14px;
  letter-spacing: 0.12em;
  border-radius: 10px;
}

.login-form__arrow {
  margin-left: 4px;
}

.login-form__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 24px;
  padding-top: 16px;
  font-size: 10px;
  color: var(--ink-300);
  border-top: 1px solid var(--line);
}

.login-form__version {
  font-family: var(--font-mono);
  letter-spacing: 0.08em;
}

.login-panel__copyright {
  margin: 26px 0 0;
  font-size: 10px;
  color: var(--ink-300);
}

@media (max-width: 1100px) {
  .login-brand__art {
    display: none;
  }

  .login-brand {
    padding: 36px 40px 28px;
  }

  .login-brand::after {
    left: 40px;
  }
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: 1fr;
    min-height: 100%;
  }

  .login-brand {
    min-height: 300px;
    padding: 30px 28px;
  }

  .login-brand__copy {
    padding: 30px 0 10px;
  }

  .login-brand h1 {
    font-size: 32px;
  }

  .login-brand__features,
  .login-brand__foot {
    display: none;
  }

  .login-panel {
    padding: 28px 20px 40px;
  }

  .login-form {
    padding: 30px 26px 24px;
  }
}
</style>
