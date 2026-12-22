<template>
  <el-container class="portal-layout">
    <el-header class="portal-header">
      <div class="portal-header-left" @click="$router.push('/portal/dashboard')">
        <el-icon :size="26" color="#34775b"><School /></el-icon>
        <span class="portal-title">实验室设备借用系统</span>
      </div>
      <div class="portal-menu-wrap" ref="menuWrapRef">
        <el-menu
          mode="horizontal"
          router
          :default-active="$route.path"
          :ellipsis="false"
          class="portal-menu"
        >
          <el-menu-item index="/portal/dashboard">首页</el-menu-item>
          <el-menu-item index="/portal/equipment">设备查询</el-menu-item>
          <el-menu-item index="/portal/applications">借用申请</el-menu-item>
          <el-menu-item index="/portal/records">我的借用</el-menu-item>
          <el-menu-item index="/portal/reminders">归还提醒</el-menu-item>
          <el-menu-item index="/portal/messages">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="msg-badge">
              消息通知
            </el-badge>
          </el-menu-item>
        </el-menu>
        <span class="menu-glider" :style="gliderStyle"></span>
      </div>
      <div class="portal-header-right">
        <el-dropdown @command="handleCommand">
          <span class="user-trigger">
            <el-avatar :size="30" style="background:#34775b">
              {{ realName.charAt(0) }}
            </el-avatar>
            <span>{{ realName }}</span>
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">个人中心</el-dropdown-item>
              <el-dropdown-item v-if="isAdmin" command="admin">管理后台</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-header>
    <el-main class="portal-main">
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { getUnreadCount } from '@/api/message'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const realName = userStore.realName
const isAdmin = userStore.isAdmin
const unreadCount = ref(0)
const menuWrapRef = ref()
const gliderStyle = ref({ opacity: 0, width: '0px' })

async function loadUnreadCount() {
  try {
    const res = await getUnreadCount()
    unreadCount.value = res.data || 0
  } catch (e) {
    // 忽略
  }
}
let timer
onMounted(() => {
  loadUnreadCount()
  timer = setInterval(loadUnreadCount, 60000)
  updateGlider()
  window.addEventListener('resize', updateGlider)
})
onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('resize', updateGlider)
})

watch(() => route.path, updateGlider)

function updateGlider() {
  nextTick(() => {
    const wrap = menuWrapRef.value
    if (!wrap) return
    const active = wrap.querySelector('.el-menu-item.is-active')
    if (!active) {
      gliderStyle.value = { opacity: 0, width: '0px' }
      return
    }
    const wrapRect = wrap.getBoundingClientRect()
    const activeRect = active.getBoundingClientRect()
    gliderStyle.value = {
      width: `${activeRect.width}px`,
      transform: `translateX(${activeRect.left - wrapRect.left}px) translateY(-50%)`,
      opacity: 1
    }
  })
}

function handleCommand(command) {
  if (command === 'profile') {
    router.push('/portal/profile')
  } else if (command === 'admin') {
    router.push('/admin/dashboard')
  } else if (command === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' })
      .then(async () => {
        await userStore.logout()
        router.push('/login')
      })
      .catch(() => {})
  }
}
</script>

<style scoped>
.portal-layout {
  min-height: 100vh;
}

.portal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  position: relative;
  background: #fff;
  border-bottom: 1px solid #e2e6e4;
  padding: 0 24px;
  height: 60px;
}

.portal-header-left {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  flex-shrink: 0;
}

.portal-title {
  font-size: 18px;
  font-weight: 600;
  color: #202522;
}

.portal-header-right {
  display: flex;
  align-items: center;
  gap: 20px;
  min-width: 0;
}

.portal-menu-wrap {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
}

.portal-menu {
  border-bottom: none !important;
  background: transparent !important;
  position: relative;
  z-index: 1;
}

.portal-menu :deep(.el-menu-item) {
  height: 60px;
  line-height: 60px;
  color: #777f7b;
  font-size: 14px;
  border-bottom: none;
  background: transparent;
  transition: color 0.2s ease;
}

.portal-menu :deep(.el-menu-item:hover) {
  color: #202522;
  background: transparent;
}

.portal-menu :deep(.el-menu-item:focus),
.portal-menu :deep(.el-menu-item:focus-visible) {
  background: transparent;
}

.portal-menu :deep(.el-menu-item.is-active) {
  color: #34775b;
  border-bottom: none;
}

.menu-glider {
  position: absolute;
  top: 50%;
  left: 0;
  height: 34px;
  border-radius: 10px;
  background: rgba(52, 119, 91, 0.16);
  box-shadow: 0 0 14px rgba(52, 119, 91, 0.32);
  transition:
    width 0.35s cubic-bezier(0.4, 0, 0.2, 1),
    transform 0.35s cubic-bezier(0.4, 0, 0.2, 1),
    opacity 0.3s ease;
  pointer-events: none;
  z-index: 0;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: #202522;
  font-size: 14px;
}

.msg-badge {
  /* 覆盖水平菜单 60px 行高，让 Badge 盒子收缩到文字高度，
     角标 sup 相对 top:0 才会落在文字右上角（否则会跑到菜单项顶部） */
  line-height: 1;
}

.portal-main {
  padding: 24px;
  background: #f6f7f6;
}
</style>