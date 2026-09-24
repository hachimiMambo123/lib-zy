<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

import { changePassword, getProfile, updateProfile } from '@/api/profile'
import { useSession } from '@/composables/useSession'
import { LOGIN_PATH } from '@/router'
import { useUserStore } from '@/stores/user'

/**
 * 个人中心（需求 M01-007）。
 *
 * 页面结构与线上一致：左侧「个人中心」维护本人资料，右侧「修改密码」。
 * 账号只读展示；姓名、手机号、邮箱、岗位可改；部门、状态、角色由管理员在用户管理里维护。
 *
 * 修改密码成功后该账号全部会话都会失效（后端清空 Redis 会话），这里清掉本地登录态
 * 并回登录页，让用户用新密码重新登录。
 */
defineOptions({ name: 'Profile' })

const userStore = useUserStore()
const router = useRouter()
const { clearLocalSession } = useSession()

const profileFormRef = ref<FormInstance>()
const passwordFormRef = ref<FormInstance>()
const loadingProfile = ref(false)
const savingProfile = ref(false)
const changingPassword = ref(false)

const profileForm = reactive({
  username: '',
  realName: '',
  mobile: '',
  email: '',
  jobTitle: '',
})

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

/** 校验口径与后端 DTO 一致，避免前端放过、后端报错 */
const profileRules: FormRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  mobile: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
}

const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入旧密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '新密码长度需为 6-32 个字符', trigger: 'blur' },
  ],
  confirmPassword: [{ required: true, message: '请再次输入新密码', trigger: 'blur' }],
}

onMounted(loadProfile)

async function loadProfile(): Promise<void> {
  loadingProfile.value = true
  try {
    const profile = await getProfile()
    profileForm.username = profile.username
    profileForm.realName = profile.realName ?? ''
    profileForm.mobile = profile.mobile ?? ''
    profileForm.email = profile.email ?? ''
    profileForm.jobTitle = profile.jobTitle ?? ''
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loadingProfile.value = false
  }
}

async function handleSaveProfile(): Promise<void> {
  if (!profileFormRef.value) {
    return
  }
  const valid = await profileFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }

  savingProfile.value = true
  try {
    const profile = await updateProfile({
      realName: profileForm.realName.trim(),
      mobile: profileForm.mobile.trim(),
      email: profileForm.email.trim(),
      jobTitle: profileForm.jobTitle.trim(),
    })
    profileForm.mobile = profile.mobile ?? ''
    profileForm.email = profile.email ?? ''
    profileForm.jobTitle = profile.jobTitle ?? ''
    // 顶部用户区的姓名取自登录态，改完即时同步，不必重新登录
    userStore.patchUserInfo({ realName: profile.realName })
    ElMessage.success('资料保存成功')
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    savingProfile.value = false
  }
}

async function handleChangePassword(): Promise<void> {
  if (!passwordFormRef.value) {
    return
  }
  const valid = await passwordFormRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.error('两次输入的新密码不一致')
    return
  }

  changingPassword.value = true
  try {
    await changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
      confirmPassword: passwordForm.confirmPassword,
    })
    ElMessage.success('密码修改成功，请重新登录')
    // 后端已清空全部会话，本地登录态一并清掉再回登录页
    clearLocalSession()
    await router.replace(LOGIN_PATH)
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    changingPassword.value = false
  }
}
</script>

<template>
  <div class="profile-page" v-loading="loadingProfile">
    <el-card class="profile-card" shadow="never">
      <template #header>
        <span class="profile-card__title">个人中心</span>
      </template>
      <el-form ref="profileFormRef" :model="profileForm" :rules="profileRules" label-width="88px">
        <el-form-item label="账号">
          <el-input v-model="profileForm.username" readonly />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="profileForm.realName" maxlength="64" />
        </el-form-item>
        <el-form-item label="手机号" prop="mobile">
          <el-input v-model="profileForm.mobile" maxlength="32" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="profileForm.email" maxlength="128" />
        </el-form-item>
        <el-form-item label="岗位" prop="jobTitle">
          <el-input v-model="profileForm.jobTitle" maxlength="64" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="profile-card__submit" :loading="savingProfile" @click="handleSaveProfile">
            保存资料
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="profile-card" shadow="never">
      <template #header>
        <span class="profile-card__title">修改密码</span>
      </template>
      <el-form
        ref="passwordFormRef"
        :model="passwordForm"
        :rules="passwordRules"
        label-width="88px"
        @keyup.enter="handleChangePassword"
      >
        <el-form-item label="旧密码" prop="oldPassword">
          <el-input v-model="passwordForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="passwordForm.newPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
        </el-form-item>
        <el-form-item>
          <el-button
            type="warning"
            class="profile-card__submit"
            :loading="changingPassword"
            @click="handleChangePassword"
          >
            修改密码
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.profile-page {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.profile-card {
  flex: 1;
  min-width: 0;
}

.profile-card__title {
  font-size: 15px;
  font-weight: 600;
}

.profile-card__submit {
  width: 100%;
}
</style>
