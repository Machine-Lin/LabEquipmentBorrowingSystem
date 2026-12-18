<template>
  <div class="logs-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="操作类型">
          <el-select v-model="query.operationType" placeholder="全部" clearable style="width: 130px" @change="search">
            <el-option v-for="(label, key) in OPERATION_TYPE" :key="key" :label="label" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间">
          <el-date-picker
            v-model="timeRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 320px"
            @change="onTimeChange"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="createTime" label="操作时间" width="170" />
        <el-table-column prop="operatorName" label="操作人" width="110">
          <template #default="{ row }">{{ row.operatorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作类型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ OPERATION_TYPE[row.operationType] || row.operationType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="targetType" label="目标对象" width="140">
          <template #default="{ row }">{{ row.targetType || '-' }}</template>
        </el-table-column>
        <el-table-column prop="targetId" label="对象ID" width="90" align="center">
          <template #default="{ row }">{{ row.targetId ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="detail" label="操作详情" min-width="200" show-overflow-tooltip />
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getLogPage } from '@/api/system'
import { OPERATION_TYPE } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, operationType: '', startTime: '', endTime: '' })
const timeRange = ref(null)

async function load() {
  loading.value = true
  try {
    const res = await getLogPage(cleanParams(query))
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
function onTimeChange() {
  if (timeRange.value) {
    query.startTime = timeRange.value[0]
    query.endTime = timeRange.value[1]
  } else {
    query.startTime = ''
    query.endTime = ''
  }
  search()
}
onMounted(load)
</script>

<style scoped>
.table-card {
  margin-top: 16px;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>