<template>
  <el-container class="admin-layout">
    <el-aside width="224px" class="admin-aside">
      <div class="admin-logo" @click="$router.push('/admin/dashboard')">
        <el-icon :size="20" color="#34775b"><Monitor /></el-icon>
        <span>管理系统后台</span>
      </div>
      <div class="admin-menu-wrap" ref="menuWrapRef">
        <el-menu
          router
          :default-active="$route.path"
          text-color="#777f7b"
          active-text-color="#34775b"
          class="admin-menu"
        >
          <el-menu-item index="/admin/dashboard">
            <el-icon><Odometer /></el-icon><span>工作台</span>
          </el-menu-item>
          <el-menu-item index="/admin/equipment">
            <el-icon><Goods /></el-icon><span>设备台账</span>
          </el-menu-item>
          <el-menu-item index="/admin/categories">
            <el-icon><FolderOpened /></el-icon><span>分类管理</span>
          </el-menu-item>
          <el-menu-item index="/admin/applications">
            <el-icon><DocumentChecked /></el-icon><span>借用审批</span>
          </el-menu-item>
          <el-menu-item index="/admin/records">
            <el-icon><RefreshLeft /></el-icon><span>归还验核</span>
          </el-menu-item>
          <el-menu-item index="/admin/overdue">
            <el-icon><AlarmClock /></el-icon><span>逾期管理</span>
          </el-menu-item>
          <el-menu-item index="/admin/statistics">
            <el-icon><TrendCharts /></el-icon><span>统计报表</span>
          </el-menu-item>
          <el-menu-item index="/admin/users">
            <el-icon><User /></el-icon><span>用户管理</span>
          </el-menu-item>
          <el-menu-item index="/admin/roles">
            <el-icon><Key /></el-icon><span>角色管理</span>
          </el-menu-item>
          <el-menu-item index="/admin/configs">
            <el-icon><Setting /></el-icon><span>系统配置</span>
          </el-menu-item>
          <el-menu-item index="/admin/logs">
            <el-icon><Tickets /></el-icon><span>操作日志</span>
          </el-menu-item>
        </el-menu>
        <span class="menu-glider" :style="gliderStyle"></span>
      </div>

      <div class="aside-footer">
        <el-dropdown @command="handleCommand">
          <span class="user-trigger">
            <el-avatar :size="30" class="user-avatar">
              {{ realName.charAt(0) }}
            </el-avatar>
            <span class="user-name">{{ realName }}</span>

          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-aside>

    <el-container>
      <el-header class="admin-header">
        <div class="admin-header-left">
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/admin/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item>{{ $route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="admin-header-right">
          <el-tag v-if="isAdmin" type="danger" size="small" effect="light">管理员</el-tag>
        </div>
      </el-header>
      <el-main class="admin-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const realName = userStore.realName
const isAdmin = userStore.isAdmin
const menuWrapRef = ref()
const gliderStyle = ref({ opacity: 0, width: '0px' })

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
      height: `${activeRect.height}px`,
      transform: `translate(${activeRect.left - wrapRect.left}px, ${activeRect.top - wrapRect.top}px)`,
      opacity: 1
    }
  })
}

watch(() => route.path, updateGlider)

onMounted(() => {
  updateGlider()
  window.addEventListener('resize', updateGlider)
  const menuEl = menuWrapRef.value && menuWrapRef.value.querySelector('.el-menu')
  if (menuEl) menuEl.addEventListener('scroll', updateGlider, { passive: true })
})

onUnmounted(() => {
  window.removeEventListener('resize', updateGlider)
  const menuEl = menuWrapRef.value && menuWrapRef.value.querySelector('.el-menu')
  if (menuEl) menuEl.removeEventListener('scroll', updateGlider)
})

function handleCommand(command) {
  if (command === 'logout') {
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
.admin-layout {
  height: 100vh;
  overflow: hidden;
}

.admin-aside {
  background: #f1f3f2;
  border-right: 1px solid #e2e6e4;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.admin-logo {
  height: 60px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 20px;
  color: #202522;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  border-bottom: 1px solid #e2e6e4;
}

.admin-menu-wrap {
  flex: 1;
  min-height: 0;
  position: relative;
  display: flex;
  flex-direction: column;
}

.admin-menu {
  flex: 1;
  min-height: 0;
  border-right: none;
  padding: 12px 8px;
  overflow-y: auto;
  background: transparent !important;
  position: relative;
  z-index: 1;
}

.admin-menu :deep(.el-menu-item) {
  height: 40px;
  line-height: 40px;
  margin-bottom: 2px;
  border-radius: 10px;
  font-size: 15px;
}

.admin-menu :deep(.el-menu-item:hover) {
  background: #e9ecea;
}

.admin-menu :deep(.el-menu-item.is-active) {
  background: transparent;
  color: #34775b;
  font-weight: 600;
}

.admin-menu :deep(.el-menu-item.is-active:hover) {
  background: transparent;
}

.admin-menu :deep(.el-menu-item.is-active) .el-icon {
  color: #34775b;
}

.menu-glider {
  position: absolute;
  top: 0;
  left: 0;
  border-radius: 10px;
  background: #ffffff;
  transition:
    transform 0.35s cubic-bezier(0.4, 0, 0.2, 1),
    width 0.35s cubic-bezier(0.4, 0, 0.2, 1),
    height 0.35s cubic-bezier(0.4, 0, 0.2, 1),
    opacity 0.3s ease;
  pointer-events: none;
  z-index: 0;
}

.aside-footer {
  flex-shrink: 0;
  padding: 12px;
  border-top: 1px solid #e2e6e4;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 8px;
  cursor: pointer;
  color: #202522;
  font-size: 14px;
}

.user-trigger:hover {
  background: #e9ecea;
}

.user-avatar {
  background: #34775b;
  color: #fff;
  font-size: 13px;
}

.user-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.admin-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #ffffff;
  border-bottom: 1px solid #e2e6e4;
  height: 60px;
  padding: 0 24px;
}

.admin-header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.admin-main {
  background: #f6f7f6;
  padding: 20px;
  overflow-y: auto;
}
</style>