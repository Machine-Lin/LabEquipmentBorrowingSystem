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
        <el-card shadow="never" class="section-card reminder-card">
          <template #header>
            <div class="card-header-row">
              <span>借用提醒</span>
              <el-link type="primary" :underline="false" @click="$router.push('/portal/reminders')">
                全部查看
              </el-link>
            </div>
          </template>
          <el-empty v-if="myReminders.length === 0 && !loadingReminders" description="暂无提醒">
            <el-button @click="$router.push('/portal/equipment')">去借设备</el-button>
          </el-empty>
          <div v-for="item in myReminders" :key="item.borrowRecordId" class="reminder-item">
            <el-icon :color="item.overdue ? '#d83b4b' : '#95651d'">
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

    <el-row :gutter="16" class="board-row">
      <el-col :span="16">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="card-header-row">
              <span>近期借用人数曲线</span>
              <span class="card-tip">最近 14 天</span>
            </div>
          </template>
          <div ref="trendChartRef" class="chart" />
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="card-header-row">
              <span>近期热门设备</span>
              <span class="card-tip">最近 30 天</span>
            </div>
          </template>
          <el-empty v-if="hotEquipment.length === 0" description="暂无借用数据" :image-size="60" class="hot-empty" />
          <div v-else ref="hotChartRef" class="chart" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :span="24">
        <el-card shadow="never" class="section-card">
          <template #header>
            <span>我的借阅日历</span>
          </template>
          <el-calendar v-model="calendarDate">
            <template #date-cell="{ data }">
              <div class="calendar-cell">
                <span class="calendar-day">{{ dayNumber(data.day) }}</span>
                <div class="calendar-items">
                  <el-popover
                    v-for="name in borrowNamesOn(data.day)"
                    :key="'b-' + name"
                    placement="top"
                    :width="300"
                    trigger="hover"
                  >
                    <template #reference>
                      <div class="calendar-item calendar-item-borrow">{{ name }}</div>
                    </template>
                    <div class="record-detail">
                      <div
                        v-for="(it, idx) in borrowDetailsOn(data.day, name)"
                        :key="idx"
                        class="detail-block"
                      >
                        <div class="detail-row"><span class="detail-label">借用时间</span>{{ it.borrowedTime }}</div>
                        <div class="detail-row"><span class="detail-label">应还时间</span>{{ it.expectReturnTime }}</div>
                        <div class="detail-row"><span class="detail-label">实际归还</span>{{ it.actualReturnTime || '-' }}</div>
                        <div class="detail-row"><span class="detail-label">借用数量</span>{{ it.borrowQuantity }}</div>
                        <div class="detail-row"><span class="detail-label">状态</span>{{ recordStatusLabel(it.status) }}</div>
                      </div>
                    </div>
                  </el-popover>
                  <el-popover
                    v-for="name in returnNamesOn(data.day)"
                    :key="'r-' + name"
                    placement="top"
                    :width="300"
                    trigger="hover"
                  >
                    <template #reference>
                      <div class="calendar-item calendar-item-return">应还 {{ name }}</div>
                    </template>
                    <div class="record-detail">
                      <div
                        v-for="(it, idx) in returnDetailsOn(data.day, name)"
                        :key="idx"
                        class="detail-block"
                      >
                        <div class="detail-row"><span class="detail-label">借用时间</span>{{ it.borrowedTime }}</div>
                        <div class="detail-row"><span class="detail-label">应还时间</span>{{ it.expectReturnTime }}</div>
                        <div class="detail-row"><span class="detail-label">实际归还</span>{{ it.actualReturnTime || '-' }}</div>
                        <div class="detail-row"><span class="detail-label">借用数量</span>{{ it.borrowQuantity }}</div>
                        <div class="detail-row"><span class="detail-label">状态</span>{{ recordStatusLabel(it.status) }}</div>
                      </div>
                    </div>
                  </el-popover>
                </div>
              </div>
            </template>
          </el-calendar>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { useUserStore } from '@/stores/user'
import { getMyReminders } from '@/api/overdue'
import { getMyApplications } from '@/api/application'
import { getMyRecords } from '@/api/record'
import { getPortalDashboard } from '@/api/dashboard'

const userStore = useUserStore()
const realName = userStore.realName
const myReminders = ref([])
const loadingReminders = ref(true)
const loadingOverview = ref(true)
const overview = ref({})

const borrowTrend = ref([])
const hotEquipment = ref([])
const myBorrowDates = ref([])
const myReturnDates = ref([])
const calendarDate = ref(new Date())
const trendChartRef = ref(null)
const hotChartRef = ref(null)
let trendChart = null
let hotChart = null

const borrowDateMap = computed(() => {
  const map = {}
  myBorrowDates.value.forEach((item) => {
    map[item.date] = item.items || []
  })
  return map
})

const returnDateMap = computed(() => {
  const map = {}
  myReturnDates.value.forEach((item) => {
    map[item.date] = item.items || []
  })
  return map
})

const RECORD_STATUS = {
  BORROWING: '借用中',
  RETURN_VERIFY_PENDING: '归还待验核',
  RETURNED: '已归还',
  ABNORMAL: '异常'
}

function dayNumber(day) {
  return day ? parseInt(day.split('-')[2], 10) : ''
}

function uniqueNames(items) {
  const names = []
  items.forEach((it) => {
    if (it.equipmentName && !names.includes(it.equipmentName)) {
      names.push(it.equipmentName)
    }
  })
  return names
}

function borrowNamesOn(day) {
  return uniqueNames(borrowDateMap.value[day] || [])
}

function returnNamesOn(day) {
  return uniqueNames(returnDateMap.value[day] || [])
}

function borrowDetailsOn(day, name) {
  return (borrowDateMap.value[day] || []).filter((it) => it.equipmentName === name)
}

function returnDetailsOn(day, name) {
  return (returnDateMap.value[day] || []).filter((it) => it.equipmentName === name)
}

function recordStatusLabel(status) {
  return RECORD_STATUS[status] || status || '-'
}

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

function renderTrendChart() {
  if (!trendChartRef.value) return
  trendChart = echarts.init(trendChartRef.value)
  const dates = borrowTrend.value.map((i) => (i.date || '').slice(5))
  trendChart.setOption({
    tooltip: {
      trigger: 'axis',
      formatter: (params) => {
        const item = borrowTrend.value[params[0].dataIndex]
        let html = `<b>${item ? item.date : ''}</b>`
        params.forEach((p) => {
          html += `<br/>${p.marker} ${p.seriesName}：${p.value}`
        })
        return html
      }
    },
    legend: { data: ['新增借用单数', '新增借用人数'], top: 0 },
    grid: { left: 10, right: 20, top: 40, bottom: 30, containLabel: true },
    xAxis: { type: 'category', data: dates, boundaryGap: false },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        name: '新增借用单数',
        type: 'line',
        smooth: true,
        data: borrowTrend.value.map((i) => i.borrowCount),
        itemStyle: { color: '#34775b' },
        areaStyle: { opacity: 0.1 }
      },
      {
        name: '新增借用人数',
        type: 'line',
        smooth: true,
        data: borrowTrend.value.map((i) => i.borrowerCount),
        itemStyle: { color: '#95651d' }
      }
    ]
  })
}

function renderHotChart() {
  if (!hotChartRef.value) return
  hotChart = echarts.init(hotChartRef.value)
  const items = [...hotEquipment.value].reverse()
  hotChart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 10, right: 40, top: 10, bottom: 10, containLabel: true },
    xAxis: { type: 'value', minInterval: 1 },
    yAxis: {
      type: 'category',
      data: items.map((i) => i.equipmentName),
      axisLabel: { width: 90, overflow: 'truncate' }
    },
    series: [
      {
        name: '借用次数',
        type: 'bar',
        data: items.map((i) => i.borrowCount),
        itemStyle: { color: '#34775b', borderRadius: [0, 4, 4, 0] },
        label: { show: true, position: 'right' }
      }
    ]
  })
}

async function loadBoard() {
  try {
    const res = await getPortalDashboard()
    borrowTrend.value = res.data.borrowTrend || []
    hotEquipment.value = res.data.hotEquipment || []
    myBorrowDates.value = res.data.myBorrowDates || []
    myReturnDates.value = res.data.myReturnDates || []
  } catch (e) {
  } finally {
    await nextTick()
    renderTrendChart()
    renderHotChart()
  }
}

function resizeCharts() {
  if (trendChart) trendChart.resize()
  if (hotChart) hotChart.resize()
}

onMounted(async () => {
  await loadReminders()
  await loadOverview()
  await loadBoard()
  window.addEventListener('resize', resizeCharts)
})

onUnmounted(() => {
  window.removeEventListener('resize', resizeCharts)
  if (trendChart) trendChart.dispose()
  if (hotChart) hotChart.dispose()
})
</script>

<style scoped>
.welcome-card {
  margin-bottom: 16px;
  background: #ffffff;
  border: 1px solid #e2e6e4;
  border-radius: 8px;
}

.welcome-content {
  padding: 10px 6px;
}

.welcome-content h2 {
  font-size: 22px;
  font-weight: 600;
  color: #202522;
  margin-bottom: 12px;
}

.welcome-content p {
  color: #777f7b;
  margin-bottom: 20px;
}

.section-card {
  margin-bottom: 16px;
}

.reminder-card {
  height: 322px;
  display: flex;
  flex-direction: column;
}

.reminder-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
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
  border-bottom: 1px solid #e2e6e4;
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
  color: #202522;
  font-weight: 500;
}

.reminder-time {
  font-size: 12px;
  color: #777f7b;
  margin-top: 4px;
}

.board-row {
  margin-top: 0;
}

.chart {
  height: 340px;
}

.hot-empty {
  height: 340px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
}

.card-tip {
  font-size: 12px;
  color: #9aa19d;
}

.calendar-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  height: 100%;
  padding: 4px 2px;
  overflow: hidden;
}

.calendar-day {
  font-size: 14px;
  color: #202522;
}

.calendar-items {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 2px;
}

.calendar-item {
  font-size: 11px;
  border-radius: 3px;
  padding: 0 4px;
  line-height: 18px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

.calendar-item-borrow {
  color: #34775b;
  background: #eef4f0;
}

.calendar-item-return {
  color: #b3541e;
  background: #fdf0e6;
}

.record-detail {
  font-size: 12px;
  color: #202522;
}

.detail-block {
  padding: 4px 0;
}

.detail-block + .detail-block {
  border-top: 1px dashed #e2e6e4;
}

.detail-row {
  display: flex;
  justify-content: space-between;
  line-height: 20px;
}

.detail-label {
  color: #777f7b;
}
</style>