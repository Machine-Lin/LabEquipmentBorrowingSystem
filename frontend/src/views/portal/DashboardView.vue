<template>
  <div class="portal-dashboard">
    <el-row :gutter="16">
      <el-col :span="16">
        <el-card shadow="never" class="welcome-card">
          <div class="welcome-content">
            <h2>你好，{{ realName }} 👋</h2>
            <p>欢迎使用实验室设备借用管理系统，您可以查询设备、提交借用申请、管理个人借用记录。</p>
            <div class="welcome-actions">
              <el-button type="primary" size="large" @click="$router.push('/portal/equipment')">
                <el-icon><Search /></el-icon>&nbsp;查询可用设备
              </el-button>
              <el-button
                v-if="myReminders.length > 0"
                type="danger"
                size="large"
                plain
                @click="$router.push('/portal/reminders')"
              >
                <el-icon><AlarmClock /></el-icon>&nbsp;您有 {{ myReminders.length }} 条归还提醒
              </el-button>
            </div>
          </div>
        </el-card>

        <el-card shadow="never" class="section-card">
          <template #header>
            <span>我的借还概览</span>
          </template>
          <el-empty v-if="loadingOverview" description="加载中..." :image-size="60" />
          <el-descriptions v-else :column="4" border>
            <el-descriptions-item label="待审批">
              <el-tag type="warning">{{ overview.pendingApproval ?? 0 }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="借用中">
              <el-tag type="primary">{{ overview.borrowing ?? 0 }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="归还待验核">
              <el-tag type="info">{{ overview.verifyPending ?? 0 }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="逾期中">
              <el-tag type="danger">{{ overview.overdue ?? 0 }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="card-header-row">
              <span>借用提醒</span>
              <el-link type="primary" :underline="false" @click="$router.push('/portal/reminders')">
                全部查看
              </el-link>
            </div>
          </template>
          <el-empty v-if="myReminders.length === 0 && !loadingReminders" description="暂无临期/逾期提醒">
            <el-button @click="$router.push('/portal/equipment')">去借设备</el-button>
          </el-empty>
          <div v-for="item in myReminders" :key="item.borrowRecordId" class="reminder-item">
            <el-icon :color="item.overdue ? '#f56c6c' : '#e6a23c'">
              <Warning />
            </el-icon>
            <div class="reminder-info">
              <div class="reminder-name">{{ item.equipmentName }}</div>
              <div class="reminder-time">
                应还：{{ item.expectReturnTime }}（{{ item.overdue ? '已逾期' : '临期' }}
                {{ item.days }} 天）
              </div>
            </div>
            <el-button size="small" type="danger" plain @click="$router.push('/portal/records')">
              去归还
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { getMyReminders } from '@/api/overdue'
import { getMyApplications } from '@/api/application'
import { getMyRecords } from '@/api/record'

const userStore = useUserStore()
const realName = userStore.realName
const myReminders = ref([])
const loadingReminders = ref(true)
const loadingOverview = ref(true)
const overview = ref({})

async function loadReminders() {
  try {
    const res = await getMyReminders()
    myReminders.value = res.data || []
  } catch (e) {
  } finally {
    loadingReminders.value = false
  }
}

async function loadOverview() {
  try {
    const [appRes, recordRes] = await Promise.all([
      getMyApplications({ page: 1, size: 1 }),
      getMyRecords({ page: 1, size: 100 })
    ])
    const apps = appRes.data.list || []
    const records = recordRes.data.list || []
    const overdue = (myReminders.value.filter((r) => r.overdue)).length
    overview.value = {
      pendingApproval: apps.filter((a) => a.status === 'PENDING').length,
      borrowing: records.filter((r) => r.status === 'BORROWING').length,
      verifyPending: records.filter((r) => r.status === 'RETURN_VERIFY_PENDING').length,
      overdue
    }
  } catch (e) {
  } finally {
    loadingOverview.value = false
  }
}

onMounted(async () => {
  await loadReminders()
  await loadOverview()
})
</script>

<style scoped>
.welcome-card {
  margin-bottom: 16px;
  background: linear-gradient(135deg, #409eff 0%, #66b1ff 100%);
  color: #fff;
  border: none;
}

.welcome-content {
  padding: 10px 6px;
}

.welcome-content h2 {
  font-size: 24px;
  margin-bottom: 12px;
}

.welcome-content p {
  color: rgba(255, 255, 255, 0.9);
  margin-bottom: 20px;
}

.section-card {
  margin-bottom: 16px;
}

.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.reminder-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 0;
  border-bottom: 1px solid #f0f2f5;
}

.reminder-item:last-child {
  border-bottom: none;
}

.reminder-info {
  flex: 1;
  min-width: 0;
}

.reminder-name {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}

.reminder-time {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
</style>