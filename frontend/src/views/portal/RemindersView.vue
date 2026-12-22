<template>
  <div class="reminders-view">
    <el-card shadow="never">
      <template #header>
        <span>临期 / 逾期提醒</span>
      </template>
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="请在应还日期前归还设备，逾期将影响您的借用信用。逾期设备请在「我的借用」中尽快归还登记。"
        style="margin-bottom: 16px"
      />
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column label="预警状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.overdue ? 'danger' : 'warning'" size="small">
              {{ row.overdue ? '已逾期' : '临期' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="equipmentName" label="设备名称" min-width="150" />
        <el-table-column label="应还时间" width="170">
          <template #default="{ row }">{{ row.expectReturnTime }}</template>
        </el-table-column>
        <el-table-column label="剩余/逾期天数" width="130" align="center">
          <template #default="{ row }">
            <span :style="{ color: row.overdue ? '#d83b4b' : '#95651d', fontWeight: 600 }">
              {{ row.days }} 天
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button size="small" type="danger" @click="goReturn(row)">去归还</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="list.length === 0 && !loading" description="暂无临期或逾期提醒 🎉" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getMyReminders } from '@/api/overdue'

const router = useRouter()
const loading = ref(true)
const list = ref([])

onMounted(async () => {
  try {
    const res = await getMyReminders()
    list.value = res.data || []
  } catch (e) {
  } finally {
    loading.value = false
  }
})

function goReturn() {
  router.push('/portal/records')
}
</script>