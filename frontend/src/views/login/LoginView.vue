<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-header">
        <el-icon :size="36" color="#409eff"><School /></el-icon>
        <h2>实验室设备借用管理系统</h2>
        <p>设备借用 · 审批 · 归还 · 统计分析一体化平台</p>
      </div>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        size="large"
        @keyup.enter="handleLogin"
      >
        <el-form-item prop="loginNo">
          <el-input v-model="form.loginNo" placeholder="请输入账号（学号/工号）" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            :prefix-icon="Lock"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
            登 录
          </el-button>
        </el-form-item>
      </el-form>
      <div class="login-footer">
        <span>还没有账号？</span>
        <el-link type="primary" @click="$router.push('/register')">立即注册</el-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({
  loginNo: '',
  password: ''
})

const rules = {
  loginNo: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.login(form.loginNo, form.password)
    ElMessage.success('登录成功')
    const redirect = route.query.redirect
    if (userStore.isAdmin) {
      // 管理员统一进入管理后台（仅保留指向后台的 redirect）
      router.push(redirect && String(redirect).startsWith('/admin') ? redirect : '/admin/dashboard')
      return
    }
    if (redirect) {
      router.push(redirect)
      return
    }
    router.push('/portal/dashboard')
  } catch (e) {
    // 错误消息已由拦截器提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1f2d3d 0%, #34495e 50%, #3a5a80 100%);
}

.login-card {
  width: 420px;
  background: #fff;
  border-radius: 10px;
  padding: 40px;
  box-shadow: 0 8px 30px rgba(0, 0, 0, 0.25);
}

.login-header {
  text-align: center;
  margin-bottom: 30px;
}

.login-header h2 {
  margin: 12px 0 6px;
  color: #303133;
  font-size: 20px;
}

.login-header p {
  color: #909399;
  font-size: 13px;
}

.login-btn {
  width: 100%;
}

.login-footer {
  text-align: center;
  margin-top: 10px;
  color: #909399;
  font-size: 14px;
}
</style>