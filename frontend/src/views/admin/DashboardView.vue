<template>
  <div class="admin-dashboard">
    <!-- 待办事项 -->
    <el-row :gutter="16" class="todo-row">
      <el-col :span="8">
        <div class="todo-card" @click="$router.push('/admin/applications')">
          <el-icon :size="40" color="#a66c20"><DocumentChecked /></el-icon>
          <div>
            <div class="todo-num">{{ todo.pendingApproval ?? '-' }}</div>
            <div class="todo-label">待审批申请</div>
          </div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="todo-card" @click="$router.push('/admin/records')">
          <el-icon :size="40" color="#737a76"><RefreshLeft /></el-icon>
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
          <div class="stat-value" style="color: #202321">{{ summary.inStock }}</div>
          <div class="stat-label">在库</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #a66c20">{{ summary.borrowed }}</div>
          <div class="stat-label">借出中</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #397a55">{{ todayReturns }}</div>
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
        <el-card shadow="never">
          <template #header>
            <div class="card-header-row">
              <span>最近动态</span>
              <el-link type="primary" :underline="false" @click="$router.push('/admin/logs')">全部日志</el-link>
            </div>
          </template>
          <el-empty v-if="recentLogs.length === 0" description="暂无动态记录" :image-size="60" />
          <el-timeline v-else>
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
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getDashboard } from '@/api/system'
import { getEquipmentStatusStatistics } from '@/api/statistics'
import { getEquipmentStatusBoard } from '@/api/equipment'
import { EQUIPMENT_STATUS, OPERATION_TYPE } from '@/constants/status'

const todo = ref({})
const summary = ref({})
const recentLogs = ref([])
const todayReturns = ref('-')
const statusChartRef = ref(null)
let chart = null

function operationLabel(t) {
  return OPERATION_TYPE[t] || t || ''
}

function renderChart(data) {
  if (!statusChartRef.value) return
  chart = echarts.init(statusChartRef.value)
  const labels = []
  const values = []
  Object.entries(data).forEach(([k, v]) => {
    if (k === 'total') return
    labels.push((EQUIPMENT_STATUS[k] && EQUIPMENT_STATUS[k].label) || k)
    values.push(v)
  })
  chart.setOption({
    color: ['#202321', '#737a76', '#a5aaa7', '#c9cfcb', '#d83b4b'],
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { color: '#737a76' } },
    series: [
      {
        type: 'pie',
        radius: ['40%', '68%'],
        center: ['50%', '46%'],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        emphasis: { label: { show: false } },
        data: labels.map((name, i) => ({ name, value: values[i] }))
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
    todayReturns.value = '-'
  } catch (e) {}
  loadBoard()

  window.addEventListener('resize', resizeChart)
})
onUnmounted(() => {
  window.removeEventListener('resize', resizeChart)
  if (chart) chart.dispose()
})

function resizeChart() {
  if (chart) chart.resize()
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
  border-radius: 8px;
  padding: 20px 24px;
  cursor: pointer;
  border: 1px solid #e5e9e7;
  box-shadow: 0 1px 2px rgba(20, 30, 25, 0.04);
}

.todo-card:hover {
  border-color: #cdd2cd;
  background: #fbfcfb;
}

.todo-num {
  font-size: 28px;
  font-weight: 600;
  color: #202321;
}

.todo-label {
  color: #737a76;
  font-size: 13px;
}

.stat-card {
  text-align: center;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  color: #202321;
}

.stat-label {
  margin-top: 6px;
  color: #737a76;
  font-size: 13px;
}

.chart-row {
  margin-top: 16px;
}

.chart {
  height: 340px;
}

.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>