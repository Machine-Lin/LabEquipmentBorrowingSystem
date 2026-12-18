<template>
  <div class="statistics-view">
    <!-- 概览指标 -->
    <el-row :gutter="16">
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value">{{ summary.equipmentTotal ?? '-' }}</div>
          <div class="stat-label">设备总数</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #397a55">{{ summary.inStock ?? '-' }}</div>
          <div class="stat-label">在库</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #a66c20">{{ summary.borrowed ?? '-' }}</div>
          <div class="stat-label">借出中</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #d83b4b">{{ summary.overdueCount ?? '-' }}</div>
          <div class="stat-label">逾期单数</div>
        </el-card>
      </el-col>
    </el-row>
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <el-card shadow="never" class="stat-card" style="background: #f8efe0">
          <div class="stat-value" style="color: #a66c20">{{ summary.pendingApproval ?? '-' }}</div>
          <div class="stat-label">待审批申请</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card" style="background: #f7f8f7">
          <div class="stat-value" style="color: #737a76">{{ summary.pendingVerify ?? '-' }}</div>
          <div class="stat-label">待验核归还</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-value" style="color: #397a55">{{ summary.todayReturns ?? '-' }}</div>
          <div class="stat-label">今日归还</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 查询条件 -->
    <el-card shadow="never" class="query-card">
      <el-form inline @submit.prevent>
        <el-form-item label="统计周期">
          <el-date-picker
            v-model="range"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 260px"
            :clearable="false"
          />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="categoryId" placeholder="全部" clearable style="width: 140px" @change="loadCharts">
            <el-option v-for="c in categoryOptions" :key="c.id" :label="c.categoryName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadCharts">查询</el-button>
          <el-button type="success" @click="handleExport('usage')">导出使用率</el-button>
          <el-button type="success" plain @click="handleExport('borrow-frequency')">导出频次</el-button>
          <el-button type="success" plain @click="handleExport('overdue')">导出逾期</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 图表 -->
    <el-row :gutter="16" class="chart-row">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span>设备使用率 TOP10</span></template>
          <div ref="usageChartRef" class="chart" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span>借用频次 TOP10</span></template>
          <div ref="freqChartRef" class="chart" />
        </el-card>
      </el-col>
    </el-row>
    <el-row :gutter="16" class="chart-row">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span>设备状态分布</span></template>
          <div ref="statusChartRef" class="chart" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><span>逾期趋势</span></template>
          <div ref="overdueChartRef" class="chart" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import {
  getStatisticsSummary,
  getUsageStatistics,
  getBorrowFrequency,
  getOverdueStatistics,
  getEquipmentStatusStatistics,
  exportStatistics
} from '@/api/statistics'
import { getCategoryTree } from '@/api/equipment'
import { EQUIPMENT_STATUS } from '@/constants/status'
import { downloadBlob, cleanParams } from '@/utils'

const summary = ref({})
const range = ref(defaultRange())
const categoryId = ref(undefined)
const categoryOptions = ref([])

function defaultRange() {
  const end = new Date()
  const start = new Date()
  start.setDate(start.getDate() - 29)
  const fmt = (d) => d.toISOString().slice(0, 10)
  return [fmt(start), fmt(end)]
}

// 图表实例与容器
const usageChartRef = ref(null)
const freqChartRef = ref(null)
const statusChartRef = ref(null)
const overdueChartRef = ref(null)
const charts = []

function initChart(elRef) {
  const chart = echarts.init(elRef.value)
  charts.push(chart)
  return chart
}

function chartParams() {
  return cleanParams({
    categoryId: categoryId.value,
    startDate: range.value ? range.value[0] : undefined,
    endDate: range.value ? range.value[1] : undefined
  })
}

async function loadSummary() {
  try {
    const res = await getStatisticsSummary()
    summary.value = res.data || {}
  } catch (e) {}
}

async function loadUsage() {
  const chart = initChart(usageChartRef)
  try {
    const res = await getUsageStatistics(chartParams())
    const items = (res.data || []).slice(0, 10)
    chart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 10, right: 40, top: 20, bottom: 30, containLabel: true },
      xAxis: { type: 'value', max: 1, axisLabel: { formatter: (v) => Math.round(v * 100) + '%' } },
      yAxis: {
        type: 'category',
        data: items.map((i) => i.equipmentName),
        axisLabel: { width: 90, overflow: 'truncate' }
      },
      series: [
        {
          name: '使用率',
          type: 'bar',
          data: items.map((i) => i.usageRate),
          itemStyle: { color: '#202321', borderRadius: [0, 4, 4, 0] },
          label: { show: true, position: 'right', formatter: (p) => (p.value * 100).toFixed(0) + '%' }
        }
      ]
    })
  } catch (e) {}
}

async function loadFrequency() {
  const chart = initChart(freqChartRef)
  try {
    const res = await getBorrowFrequency(chartParams())
    const items = (res.data || []).slice(0, 10)
    chart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 10, right: 30, top: 20, bottom: 30, containLabel: true },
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
          itemStyle: { color: '#737a76', borderRadius: [0, 4, 4, 0] }
        }
      ]
    })
  } catch (e) {}
}

async function loadStatus() {
  const chart = initChart(statusChartRef)
  try {
    const res = await getEquipmentStatusStatistics()
    const data = res.data && res.data.board ? res.data.board : res.data
    const labels = []
    const values = []
    Object.entries(data || {}).forEach(([k, v]) => {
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
          radius: ['38%', '66%'],
          center: ['50%', '46%'],
          avoidLabelOverlap: true,
          itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
          label: { show: false },
          emphasis: { label: { show: false } },
          data: labels.map((name, i) => ({ name, value: values[i] }))
        }
      ]
    })
  } catch (e) {}
}

async function loadOverdue() {
  const chart = initChart(overdueChartRef)
  try {
    const res = await getOverdueStatistics(chartParams())
    const trend = (res.data && res.data.trend) || []
    chart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 30, right: 20, top: 30, bottom: 30 },
      xAxis: { type: 'category', data: trend.map((i) => i.month) },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          name: '逾期单数',
          type: 'line',
          smooth: true,
          data: trend.map((i) => i.count),
          itemStyle: { color: '#d83b4b' },
          areaStyle: { opacity: 0.12, color: '#d83b4b' }
        }
      ]
    })
  } catch (e) {}
}

function loadCharts() {
  charts.forEach((c) => c.dispose())
  charts.length = 0
  loadUsage()
  loadFrequency()
  loadStatus()
  loadOverdue()
}

async function handleExport(type) {
  try {
    const res = await exportStatistics({ type, ...chartParams() })
    downloadBlob(res, `statistics_${type}.csv`)
  } catch (e) {}
}

async function loadCategories() {
  try {
    const res = await getCategoryTree()
    categoryOptions.value = res.data || []
  } catch (e) {}
}

function resizeChart() {
  charts.forEach((c) => c.resize())
}

onMounted(async () => {
  loadSummary()
  loadCategories()
  loadCharts()
  window.addEventListener('resize', resizeChart)
})
onUnmounted(() => {
  window.removeEventListener('resize', resizeChart)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.stat-row,
.query-card {
  margin-top: 16px;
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
  height: 320px;
}
</style>