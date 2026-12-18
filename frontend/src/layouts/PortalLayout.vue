<template>
  <el-container class="portal-layout">
    <el-header class="portal-header">
      <div class="portal-header-left" @click="$router.push('/portal/dashboard')">
        <el-icon :size="26" color="#d83b4b"><School /></el-icon>
        <span class="portal-title">实验室设备借用系统</span>
      </div>
      <div class="portal-header-right">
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
        <el-dropdown @command="handleCommand">
          <span class="user-trigger">
            <el-avatar :size="30" style="background:#202321">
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
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { getUnreadCount } from '@/api/message'

const router = useRouter()
const userStore = useUserStore()
const realName = userStore.realName
const isAdmin = userStore.isAdmin
const unreadCount = ref(0)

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
})
onUnmounted(() => clearInterval(timer))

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
  background: #fff;
  border-bottom: 1px solid #e5e9e7;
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
  color: #202321;
}

.portal-header-right {
  display: flex;
  align-items: center;
  gap: 20px;
  min-width: 0;
}

.portal-menu {
  border-bottom: none !important;
}

.portal-menu :deep(.el-menu-item) {
  height: 60px;
  line-height: 60px;
  color: #737a76;
  font-size: 14px;
  border-bottom: 2px solid transparent;
}

.portal-menu :deep(.el-menu-item:hover) {
  color: #202321;
}

.portal-menu :deep(.el-menu-item.is-active) {
  color: #d83b4b;
  border-bottom-color: #d83b4b;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: #202321;
  font-size: 14px;
}

.msg-badge {
  /* 覆盖水平菜单 60px 行高，让 Badge 盒子收缩到文字高度，
     角标 sup 相对 top:0 才会落在文字右上角（否则会跑到菜单项顶部） */
  line-height: 1;
}

.portal-main {
  padding: 24px;
  background: #f4f6f5;
}
</style>