<template>
  <div class="messages-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="消息类型">
          <el-select v-model="query.msgType" placeholder="全部类型" clearable style="width: 150px" @change="search">
            <el-option v-for="(v, k) in MESSAGE_TYPE" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="已读状态">
          <el-select v-model="query.isRead" placeholder="全部" clearable style="width: 120px" @change="search">
            <el-option label="已读" :value="1" />
            <el-option label="未读" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
          <el-button type="success" plain @click="handleAllRead">全部标为已读</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe @row-click="openDetail">
        <el-table-column label="标题" min-width="180">
          <template #default="{ row }">
            <div :style="{ fontWeight: row.isRead == 1 ? 'normal' : 'bold' }">
              <el-tag
                v-if="row.isRead == 0"
                type="danger"
                size="small"
                effect="dark"
                style="margin-right: 6px"
              >
                未读
              </el-tag>
              {{ row.title }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(MESSAGE_TYPE, row.msgType)" size="small">
              {{ statusLabel(MESSAGE_TYPE, row.msgType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ row.createTime }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button v-if="row.isRead == 0" size="small" type="primary" @click.stop="handleRead(row)">
              标为已读
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pagination"
        background
        layout="total, prev, pager, next"
        :total="total"
        :page-size="query.size"
        v-model:current-page="query.page"
        @current-change="load"
      />
    </el-card>

    <el-dialog v-model="detailVisible" title="消息详情" width="520px">
      <div v-if="detail">
        <h3 style="margin-bottom: 8px">{{ detail.title }}</h3>
        <div style="color: #909399; font-size: 12px; margin-bottom: 16px">{{ detail.createTime }}</div>
        <div style="white-space: pre-wrap; line-height: 1.8">{{ detail.content }}</div>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getMessages, markMessageRead, markAllRead } from '@/api/message'
import { MESSAGE_TYPE, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, msgType: '', isRead: undefined })

async function load() {
  loading.value = true
  try {
    const res = await getMessages(cleanParams(query))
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

function openDetail(row) {
  detail.value = row
  detailVisible.value = true
  if (row.isRead == 0) {
    handleRead(row)
  }
}

async function handleRead(row) {
  await markMessageRead(row.id)
  row.isRead = 1
}

async function handleAllRead() {
  await markAllRead()
  ElMessage.success('全部消息已标记为已读')
  load()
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
:deep(.el-table__row) {
  cursor: pointer;
}
</style>