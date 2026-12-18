<template>
  <el-container class="admin-layout">
    <el-aside width="224px" class="admin-aside">
      <div class="admin-logo" @click="$router.push('/admin/dashboard')">
        <el-icon :size="20" color="#d83b4b"><Monitor /></el-icon>
        <span>管理系统后台</span>
      </div>
      <el-menu
        router
        :default-active="$route.path"
        background-color="#f0f2f1"
        text-color="#737a76"
        active-text-color="#d83b4b"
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

      <div class="aside-footer">
        <el-dropdown @command="handleCommand">
          <span class="user-trigger">
            <el-avatar :size="30" class="user-avatar">
              {{ realName.charAt(0) }}
            </el-avatar>
            <span class="user-name">{{ realName }}</span>
            <el-icon><ArrowDown /></el-icon>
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
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()
const realName = userStore.realName
const isAdmin = userStore.isAdmin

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
  min-height: 100vh;
}

.admin-aside {
  background: #f0f2f1;
  border-right: 1px solid #e5e9e7;
  display: flex;
  flex-direction: column;
  overflow-x: hidden;
}

.admin-logo {
  height: 60px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 20px;
  color: #202321;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  border-bottom: 1px solid #e5e9e7;
}

.admin-menu {
  flex: 1;
  border-right: none;
  padding: 12px 8px;
  overflow-y: auto;
}

.admin-menu :deep(.el-menu-item) {
  height: 40px;
  line-height: 40px;
  margin-bottom: 2px;
  border-radius: 6px;
  font-size: 13px;
}

.admin-menu :deep(.el-menu-item:hover) {
  background: #f7f8f7;
}

.admin-menu :deep(.el-menu-item.is-active) {
  background: #ffffff;
  color: #d83b4b;
  font-weight: 500;
}

.admin-menu :deep(.el-menu-item.is-active) .el-icon {
  color: #d83b4b;
}

.aside-footer {
  flex-shrink: 0;
  padding: 12px;
  border-top: 1px solid #e5e9e7;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  color: #202321;
  font-size: 13px;
}

.user-trigger:hover {
  background: #f7f8f7;
}

.user-avatar {
  background: #202321;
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
  border-bottom: 1px solid #e5e9e7;
  height: 60px;
  padding: 0 24px;
}

.admin-header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.admin-main {
  background: #f4f6f5;
  padding: 20px;
  overflow-y: auto;
}
</style>