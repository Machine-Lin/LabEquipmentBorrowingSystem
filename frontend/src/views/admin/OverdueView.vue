<template>
  <div class="overdue-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="借用人/设备名称" clearable style="width: 180px" @keyup.enter="search" @clear="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="realName" label="借用人" width="100" />
        <el-table-column prop="equipmentName" label="设备名称" min-width="140" />
        <el-table-column prop="borrowedTime" label="借出时间" width="160" />
        <el-table-column prop="expectReturnTime" label="应还时间" width="160" />
        <el-table-column label="逾期天数" width="100" align="center">
          <template #default="{ row }">
            <span style="color: #d83b4b; font-weight: 600">{{ row.overdueDays }}</span>
          </template>
        </el-table-column>
        <el-table-column label="催还次数" width="90" align="center">
          <template #default="{ row }">{{ row.remindCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(RECORD_STATUS, row.status)" size="small">
              {{ statusLabel(RECORD_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openDetail(row)">详情</el-button>
            <el-button size="small" type="warning" @click="handleRecall(row)">催还</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pagination"
        background
        layout="total, prev, pager, next, sizes"
        :total="total"
        :page-sizes="[10, 20, 50]"
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        @current-change="load"
        @size-change="load"
      />
    </el-card>

    <!-- 逾期详情（含提醒记录） -->
    <el-drawer v-model="detailVisible" title="逾期详情" size="520px">
      <el-descriptions v-if="detail" :column="2" border size="small" style="margin-bottom: 20px">
        <el-descriptions-item label="借用人">{{ detail.realName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="设备名称">{{ detail.equipmentName }}</el-descriptions-item>
        <el-descriptions-item label="借出时间">{{ detail.borrowedTime }}</el-descriptions-item>
        <el-descriptions-item label="应还时间">{{ detail.expectReturnTime }}</el-descriptions-item>
        <el-descriptions-item label="逾期天数">{{ detail.overdueDays }} 天</el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <el-tag :type="statusType(RECORD_STATUS, detail.status)" size="small">
            {{ statusLabel(RECORD_STATUS, detail.status) }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <div class="section-title">提醒 / 催还记录</div>
      <el-timeline v-if="reminders.length > 0">
        <el-timeline-item
          v-for="item in reminders"
          :key="item.id"
          :timestamp="item.remindTime"
          size="small"
        >
          <el-tag :type="remindTypeInfo(item.remindType).type" size="small" style="margin-right: 8px">
            {{ remindTypeInfo(item.remindType).label }}
          </el-tag>
          {{ item.result || '-' }}
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无提醒记录" :image-size="60" />
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOverdueList, getReminders, manualRecall } from '@/api/overdue'
import { RECORD_STATUS, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, keyword: '' })

async function load() {
  loading.value = true
  try {
    const res = await getOverdueList(cleanParams(query))
    list.value = res.data.list || []
    total.value = res.data.total
  } catch (e) {
  } finally {
    loading.value = false
  }
}
function search() {
  query.page = 1
  load()
}
onMounted(load)

const detailVisible = ref(false)
const detail = ref(null)
const reminders = ref([])

const REMIND_TYPE_LABEL = {
  NEAR_EXPIRY: { label: '临期提醒', type: 'primary' },
  OVERDUE: { label: '逾期提醒', type: 'danger' },
  RECALL: { label: '人工催还', type: 'warning' }
}
function remindTypeInfo(type) {
  return REMIND_TYPE_LABEL[type] || { label: type || '-', type: 'info' }
}

async function openDetail(row) {
  detail.value = row
  reminders.value = []
  detailVisible.value = true
  try {
    const res = await getReminders({ page: 1, size: 50, borrowRecordId: row.id })
    reminders.value = res.data.list || []
  } catch (e) {}
}

async function handleRecall(row) {
  let result = ''
  try {
    const { value } = await ElMessageBox.prompt(
      `确认对 ${row.realName} 借用「${row.equipmentName}」发起催还吗？`,
      '手动催还',
      {
        confirmButtonText: '确认催还',
        cancelButtonText: '取消',
        inputPlaceholder: '催还说明（可选）'
      }
    )
    result = value || ''
  } catch (e) {
    return
  }
  await manualRecall(row.id, { result })
  ElMessage.success('催还通知已发送')
  load()
  if (detailVisible.value && detail.value && detail.value.id === row.id) {
    openDetail(row)
  }
}
</script>

<style scoped>
.table-card {
  margin-top: 16px;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #202321;
  margin-bottom: 16px;
}
</style>