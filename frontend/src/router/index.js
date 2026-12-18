import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/login/RegisterView.vue'),
    meta: { title: '注册', public: true }
  },
  {
    path: '/portal',
    component: () => import('@/layouts/PortalLayout.vue'),
    meta: { requiresAuth: true, title: '设备借用门户' },
    children: [
      {
        path: '',
        redirect: '/portal/dashboard'
      },
      {
        path: 'dashboard',
        name: 'PortalDashboard',
        component: () => import('@/views/portal/DashboardView.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'equipment',
        name: 'PortalEquipment',
        component: () => import('@/views/portal/EquipmentView.vue'),
        meta: { title: '设备查询' }
      },
      {
        path: 'equipment/:id',
        name: 'PortalEquipmentDetail',
        component: () => import('@/views/portal/EquipmentDetailView.vue'),
        meta: { title: '设备详情' }
      },
      {
        path: 'applications',
        name: 'PortalApplications',
        component: () => import('@/views/portal/ApplicationsView.vue'),
        meta: { title: '我的申请' }
      },
      {
        path: 'records',
        name: 'PortalRecords',
        component: () => import('@/views/portal/RecordsView.vue'),
        meta: { title: '借用记录' }
      },
      {
        path: 'messages',
        name: 'PortalMessages',
        component: () => import('@/views/portal/MessagesView.vue'),
        meta: { title: '消息通知' }
      },
      {
        path: 'reminders',
        name: 'PortalReminders',
        component: () => import('@/views/portal/RemindersView.vue'),
        meta: { title: '归还提醒' }
      },
      {
        path: 'profile',
        name: 'PortalProfile',
        component: () => import('@/views/portal/ProfileView.vue'),
        meta: { title: '个人中心' }
      }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, requiresAdmin: true, title: '管理后台' },
    children: [
      {
        path: '',
        redirect: '/admin/dashboard'
      },
      {
        path: 'dashboard',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/DashboardView.vue'),
        meta: { title: '工作台' }
      },
      {
        path: 'equipment',
        name: 'AdminEquipment',
        component: () => import('@/views/admin/EquipmentView.vue'),
        meta: { title: '设备台账' }
      },
      {
        path: 'categories',
        name: 'AdminCategories',
        component: () => import('@/views/admin/CategoryView.vue'),
        meta: { title: '分类管理' }
      },
      {
        path: 'applications',
        name: 'AdminApplications',
        component: () => import('@/views/admin/ApprovalView.vue'),
        meta: { title: '借用审批' }
      },
      {
        path: 'records',
        name: 'AdminRecords',
        component: () => import('@/views/admin/VerifyView.vue'),
        meta: { title: '归还验核' }
      },
      {
        path: 'overdue',
        name: 'AdminOverdue',
        component: () => import('@/views/admin/OverdueView.vue'),
        meta: { title: '逾期管理' }
      },
      {
        path: 'statistics',
        name: 'AdminStatistics',
        component: () => import('@/views/admin/StatisticsView.vue'),
        meta: { title: '统计报表' }
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/UsersView.vue'),
        meta: { title: '用户管理' }
      },
      {
        path: 'roles',
        name: 'AdminRoles',
        component: () => import('@/views/admin/RolesView.vue'),
        meta: { title: '角色管理' }
      },
      {
        path: 'configs',
        name: 'AdminConfigs',
        component: () => import('@/views/admin/ConfigsView.vue'),
        meta: { title: '系统配置' }
      },
      {
        path: 'logs',
        name: 'AdminLogs',
        component: () => import('@/views/admin/LogsView.vue'),
        meta: { title: '操作日志' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/portal/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 全局路由守卫：登录校验 + 角色分流（系统设计文档 1.3）
router.beforeEach((to, from, next) => {
  const userStore = useUserStore()
  document.title = to.meta.title
    ? `${to.meta.title} - 实验室设备借用管理系统`
    : '实验室设备借用管理系统'

  if (to.meta.public) {
    // 已登录访问登录/注册页直接回首页
    if (userStore.isLoggedIn && to.path === '/login') {
      next(userStore.isAdmin ? '/admin/dashboard' : '/portal/dashboard')
      return
    }
    next()
    return
  }

  if (!userStore.isLoggedIn) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }

  if (to.meta.requiresAdmin) {
    if (!userStore.isAdmin) {
      next('/portal/dashboard')
      return
    }
  }

  // 管理员不允许进入用户端，统一引导到管理后台
  if (to.path.startsWith('/portal') && userStore.isAdmin) {
    next('/admin/dashboard')
    return
  }

  next()
})

export default router