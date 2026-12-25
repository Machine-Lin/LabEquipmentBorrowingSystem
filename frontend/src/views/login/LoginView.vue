<template>
  <div class="login-page">
    <div class="light-sweep light-sweep--1"></div>
    <div class="light-sweep light-sweep--2"></div>
    <div class="light-sweep light-sweep--3"></div>
    <div class="login-card">
      <div class="login-header">
        <el-icon :size="36" color="#34775b"><School /></el-icon>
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
  position: relative;
  overflow: hidden;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f6f7f6;
}

/* 多道斜向追光：从不同角度、不同周期周期性扫过全页 */
.light-sweep {
  position: absolute;
  top: -30%;
  bottom: -30%;
  left: -70%;
  width: 42%;
  background: linear-gradient(
    100deg,
    transparent 0%,
    rgba(52, 119, 91, 0.05) 30%,
    rgba(52, 119, 91, 0.16) 50%,
    rgba(52, 119, 91, 0.05) 70%,
    transparent 100%
  );
  filter: blur(2px);
  pointer-events: none;
}

.light-sweep--1 {
  transform: skewX(-16deg);
  animation: light-sweep 7s ease-in-out infinite;
}

.light-sweep--2 {
  transform: skewX(24deg);
  background: linear-gradient(
    100deg,
    transparent 0%,
    rgba(52, 119, 91, 0.04) 30%,
    rgba(52, 119, 91, 0.12) 50%,
    rgba(52, 119, 91, 0.04) 70%,
    transparent 100%
  );
  animation: light-sweep 9.5s ease-in-out infinite reverse;
}

.light-sweep--3 {
  transform: skewX(-40deg);
  width: 48%;
  background: linear-gradient(
    100deg,
    transparent 0%,
    rgba(52, 119, 91, 0.04) 30%,
    rgba(52, 119, 91, 0.14) 50%,
    rgba(52, 119, 91, 0.04) 70%,
    transparent 100%
  );
  animation: light-sweep 12s ease-in-out infinite;
}

@keyframes light-sweep {
  0% {
    left: -70%;
  }
  100% {
    left: 130%;
  }
}

.login-card {
  position: relative;
  z-index: 1;
  width: 420px;
  background: #fff;
  border: 1px solid #e2e6e4;
  border-radius: 8px;
  padding: 40px;
  box-shadow: 0 12px 40px rgba(32, 37, 34, 0.08);
}

.login-header {
  text-align: center;
  margin-bottom: 30px;
}

.login-header h2 {
  margin: 12px 0 6px;
  color: #202522;
  font-size: 20px;
}

.login-header p {
  color: #777f7b;
  font-size: 13px;
}

.login-btn {
  width: 100%;
}

.login-footer {
  text-align: center;
  margin-top: 10px;
  color: #777f7b;
  font-size: 14px;
}
</style>