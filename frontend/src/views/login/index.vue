<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'

import { HOME_PATH } from '@/router'
import { useUserStore } from '@/stores/user'

/**
 * 登录页。
 *
 * 交互与线上系统一致：账号 + 密码 + 全宽「登入」按钮，密码框带显隐切换（需求 M01-002）。
 * 校验失败的提示语直接采用后端返回（账号不存在与密码错误统一为「用户名或密码错误」），
 * 前端不再二次加工，避免前后端两套口径。
 */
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
    // 登录前被拦下的目标页优先，其余情况回主页
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect || HOME_PATH)
  } catch {
    // 失败提示由 axios 拦截器统一弹出，这里只需把按钮恢复可点
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-page__panel">
      <el-card class="login-card" shadow="always">
        <h1 class="login-card__title">{{ appTitle }}</h1>
        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入账号"
              :prefix-icon="User"
              clearable
            />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>
          <el-form-item>
            <el-button
              type="primary"
              class="login-card__submit"
              :loading="submitting"
              @click="handleLogin"
            >
              登入
            </el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  /* 背景插画为本项目自绘素材（等距 3D 的图纸与文档主题，浅蓝渐变），
     不使用参考线上的插画文件；留白在左、主体在右，表单卡片正好落在留白区 */
  background-color: #e8f1fd;
  background-image: url('@/assets/login-background.webp');
  background-repeat: no-repeat;
  background-position: right center;
  background-size: cover;
}

.login-page__panel {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  /* 与线上一致：表单卡片居中偏左，右侧留给背景插画 */
  padding-right: 40%;
}

/* 窄屏下插画会被裁掉大半，卡片改为居中，避免和插画主体重叠 */
@media (max-width: 900px) {
  .login-page__panel {
    padding-right: 0;
  }
}

.login-card {
  width: 360px;
  padding: 4px;
}

.login-card__title {
  margin: 4px 0 24px;
  font-size: 20px;
  font-weight: 600;
  text-align: center;
  color: var(--el-text-color-primary);
}

.login-card__submit {
  width: 100%;
}

.login-card :deep(.el-form-item) {
  margin-bottom: 18px;
}
</style>
