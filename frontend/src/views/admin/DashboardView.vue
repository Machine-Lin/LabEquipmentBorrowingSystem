<template>
  <div class="admin-dashboard">
    <!-- 待办事项 -->
    <el-row :gutter="16" class="todo-row">
      <el-col :span="8">
        <div class="todo-card" @click="$router.push('/admin/applications')">
          <el-icon :size="40" color="#95651d"><DocumentChecked /></el-icon>
          <div>
            <div class="todo-num">{{ todo.pendingApproval ?? '-' }}</div>
            <div class="todo-label">待审批申请</div>
          </div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="todo-card" @click="$router.push('/admin/records')">
          <el-icon :size="40" color="#777f7b"><RefreshLeft /></el-icon>
          <div>
            <div class="todo-num">{{ todo.pendingVerify ?? '-' }}</div>
            <div class="todo-label">待验核归还</div>
          </div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="todo-card" @click="$router.push('/admin/overdue')">
          <el-icon :size="40" color="#d83b4b"><AlarmClock /></el-icon>
          <div>
            <div class="todo-num">{{ todo.overdueCount ?? '-' }}</div>
            <div class="todo-label">逾期设备</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 统计概览 -->
    <el-row :gutter="16">
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value">{{ summary.equipmentTotal }}</div>
          <div class="stat-label">设备总数</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #34775b">{{ summary.inStock }}</div>
          <div class="stat-label">在库</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #95651d">{{ summary.borrowed }}</div>
          <div class="stat-label">借出中</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #34775b">{{ todayReturns }}</div>
          <div class="stat-label">今日归还</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="chart-row">
      <el-col :span="14">
        <el-card shadow="never">
          <template #header><span>设备状态分布</span></template>
          <div ref="statusChartRef" class="chart" />
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card shadow="never" class="activity-card">
          <template #header>
            <div class="card-header-row">
              <span>最近动态</span>
              <el-link type="primary" :underline="false" @click="$router.push('/admin/logs')">全部日志</el-link>
            </div>
          </template>
          <div v-if="recentLogs.length === 0" class="activity-empty">
            <el-empty description="暂无动态记录" :image-size="60" />
          </div>
          <div v-else class="activity-list">
            <el-timeline>
              <el-timeline-item
                v-for="log in recentLogs"
                :key="log.id"
                :timestamp="log.createTime"
                size="small"
              >
                <b>{{ log.operatorName }}</b> {{ operationLabel(log.operationType) }}
                {{ log.targetLabel || log.detail }}
              </el-timeline-item>
            </el-timeline>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 数据看板：与用户端一致 -->
    <el-row :gutter="16" class="board-row">
      <el-col :span="16">
        <el-card shadow="never">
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
        <el-card shadow="never">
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
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { getDashboard } from '@/api/system'
import { getEquipmentStatusStatistics } from '@/api/statistics'
import { getEquipmentStatusBoard } from '@/api/equipment'
import { EQUIPMENT_STATUS, OPERATION_TYPE, statusColor } from '@/constants/status'

const todo = ref({})
const summary = ref({})
const recentLogs = ref([])
const todayReturns = ref('-')
const borrowTrend = ref([])
const hotEquipment = ref([])
const statusChartRef = ref(null)
const trendChartRef = ref(null)
const hotChartRef = ref(null)
let chart = null
let trendChart = null
let hotChart = null

function operationLabel(t) {
  return OPERATION_TYPE[t] || t || ''
}

function renderChart(data) {
  if (!statusChartRef.value) return
  chart = echarts.init(statusChartRef.value)
  const items = []
  Object.entries(data).forEach(([k, v]) => {
    if (k === 'total') return
    items.push({
      name: (EQUIPMENT_STATUS[k] && EQUIPMENT_STATUS[k].label) || k,
      value: v,
      itemStyle: { color: statusColor(EQUIPMENT_STATUS, k) }
    })
  })
  chart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { color: '#777f7b' } },
    series: [
      {
        type: 'pie',
        radius: ['40%', '68%'],
        center: ['50%', '46%'],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        emphasis: { label: { show: false } },
        data: items
      }
    ]
  })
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
    const res = await getEquipmentStatusStatistics()
    renderChart(res.data && res.data.board ? res.data.board : res.data)
  } catch (e) {
    try {
      const res2 = await getEquipmentStatusBoard()
      renderChart(res2.data)
    } catch (e2) {}
  }
}

onMounted(async () => {
  try {
    const res = await getDashboard()
    todo.value = res.data.todo || {}
    summary.value = res.data.summary || {}
    recentLogs.value = res.data.recentLogs || []
    borrowTrend.value = res.data.borrowTrend || []
    hotEquipment.value = res.data.hotEquipment || []
    todayReturns.value = '-'
  } catch (e) {}
  loadBoard()
  await nextTick()
  renderTrendChart()
  renderHotChart()

  window.addEventListener('resize', resizeCharts)
})
onUnmounted(() => {
  window.removeEventListener('resize', resizeCharts)
  if (chart) chart.dispose()
  if (trendChart) trendChart.dispose()
  if (hotChart) hotChart.dispose()
})

function resizeCharts() {
  if (chart) chart.resize()
  if (trendChart) trendChart.resize()
  if (hotChart) hotChart.resize()
}
</script>

<style scoped>
.todo-row {
  margin-bottom: 16px;
}

.todo-card {
  display: flex;
  align-items: center;
  gap: 20px;
  background: #fff;
  border-radius: 10px;
  padding: 20px 24px;
  cursor: pointer;
  border: 1px solid #e2e6e4;
}

.todo-card:hover {
  border-color: #d5dad7;
  background: #fbfcfb;
}

.todo-num {
  font-size: 28px;
  font-weight: 700;
  color: #202522;
}

.todo-label {
  color: #777f7b;
  font-size: 13px;
}

.stat-card {
  text-align: center;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  color: #202522;
}

.stat-label {
  margin-top: 6px;
  color: #777f7b;
  font-size: 13px;
}

.chart-row {
  margin-top: 16px;
}

.board-row {
  margin-top: 16px;
}

.chart {
  height: 340px;
}

.activity-list {
  height: 340px;
  overflow-y: auto;
}

.activity-empty {
  height: 340px;
  display: flex;
  align-items: center;
  justify-content: center;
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

.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>