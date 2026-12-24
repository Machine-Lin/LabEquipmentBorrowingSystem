<template>
  <div class="applications-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="search">
            <el-option v-for="(v, k) in APPLICATION_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
          <el-button @click="$router.push('/portal/equipment')">发起新申请</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="applicationNo" label="申请编号" width="160" />
        <el-table-column prop="equipmentName" label="设备名称" min-width="140" />
        <el-table-column prop="borrowQuantity" label="数量" width="70" align="center" />
        <el-table-column prop="expectStartTime" label="开始时间" width="160" />
        <el-table-column prop="expectEndTime" label="归还时间" width="160" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(APPLICATION_STATUS, row.status)" size="small">
              {{ statusLabel(APPLICATION_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="申请时间" width="160" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <div class="ops-cell">
              <el-button size="small" @click="openDetail(row.id)">详情</el-button>
              <el-button
                v-if="row.status === 'DRAFT' || row.status === 'REJECTED'"
                size="small"
                type="primary"
                @click="openEdit(row)"
              >
                修改
              </el-button>
              <el-button
                v-if="row.status === 'DRAFT' || row.status === 'REJECTED'"
                size="small"
                type="success"
                @click="handleSubmit(row)"
              >
                提交
              </el-button>
              <el-button
                v-if="row.status === 'DRAFT' || row.status === 'PENDING'"
                size="small"
                type="warning"
                @click="handleCancel(row)"
              >
                取消
              </el-button>
            </div>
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

    <el-dialog v-model="detailVisible" title="申请详情" width="600px">
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="申请编号">{{ detail.applicationNo }}</el-descriptions-item>
        <el-descriptions-item label="设备名称">{{ detail.equipmentName }}</el-descriptions-item>
        <el-descriptions-item label="借用数量">{{ detail.borrowQuantity }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(APPLICATION_STATUS, detail.status)" size="small">
            {{ statusLabel(APPLICATION_STATUS, detail.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ detail.expectStartTime }}</el-descriptions-item>
        <el-descriptions-item label="归还时间">{{ detail.expectEndTime }}</el-descriptions-item>
        <el-descriptions-item label="用途" :span="2">
          {{ detail.purpose || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="审批意见" :span="2">
          {{ detail.approveRemark || '-' }}
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.approveSource" label="审批来源" :span="2">
          <el-tag v-if="detail.approveSource === 'AI'" type="primary" effect="plain" size="small">AI 智能审批</el-tag>
          <el-tag v-else type="info" effect="plain" size="small">人工审批</el-tag>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.approveTime" label="审批通过时间" :span="2">
          {{ detail.approveTime }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 编辑申请 -->
    <el-dialog v-model="editVisible" title="修改申请" width="520px" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="100px">
        <el-form-item label="设备名称">
          <el-input :model-value="editForm.equipmentName" disabled />
        </el-form-item>
        <el-form-item label="借用数量" prop="borrowQuantity">
          <el-input-number v-model="editForm.borrowQuantity" :min="1" :max="editForm.maxQuantity || 1" />
        </el-form-item>
        <el-form-item label="开始时间" prop="expectStartTime">
          <el-date-picker v-model="editForm.expectStartTime" type="datetime" style="width: 100%" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="结束时间" prop="expectEndTime">
          <el-date-picker v-model="editForm.expectEndTime" type="datetime" style="width: 100%" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="用途" prop="purpose">
          <el-input v-model="editForm.purpose" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMyApplications,
  getMyApplicationDetail,
  updateApplication,
  submitApplication,
  cancelApplication
} from '@/api/application'
import { APPLICATION_STATUS, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, status: '' })

async function load() {
  loading.value = true
  try {
    const res = await getMyApplications(cleanParams(query))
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

// 定时静默刷新：后台 AI 自动审批无需管理员介入，前端轮询以实时展示审批结果
let refreshTimer = null
async function silentLoad() {
  try {
    const res = await getMyApplications(cleanParams(query))
    list.value = res.data.list || []
    total.value = res.data.total
  } catch (e) {}
}
onMounted(() => {
  load()
  refreshTimer = setInterval(silentLoad, 30000)
})
onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})

// 详情
const detailVisible = ref(false)
const detail = ref(null)
async function openDetail(id) {
  try {
    const res = await getMyApplicationDetail(id)
    detail.value = res.data
    detailVisible.value = true
  } catch (e) {}
}

// 提交 / 取消
async function handleSubmit(row) {
  await ElMessageBox.confirm(`确认提交申请「${row.applicationNo}」吗？`, '提示', { type: 'warning' })
  const res = await submitApplication(row.id)
  if (res?.data?.status === 'APPROVED') {
    ElMessage.success('已提交，AI 自动审批已通过')
  } else {
    ElMessage.success('已提交，等待管理员审批')
  }
  load()
}

async function handleCancel(row) {
  await ElMessageBox.confirm(`确认取消申请「${row.applicationNo}」吗？`, '提示', { type: 'warning' })
  await cancelApplication(row.id)
  ElMessage.success('已取消')
  load()
}

// 编辑
const editVisible = ref(false)
const editFormRef = ref()
const saving = ref(false)
const editForm = reactive({
  id: null,
  equipmentId: null,
  equipmentName: '',
  maxQuantity: 1,
  borrowQuantity: 1,
  expectStartTime: '',
  expectEndTime: '',
  purpose: ''
})
const editRules = {
  borrowQuantity: [{ required: true, message: '请输入数量', trigger: 'change' }],
  expectStartTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  expectEndTime: [{ required: true, message: '请选择归还时间', trigger: 'change' }],
  purpose: [{ required: true, message: '请填写用途', trigger: 'blur' }]
}

async function openEdit(row) {
  try {
    const res = await getMyApplicationDetail(row.id)
    const d = res.data
    editForm.id = d.id
    editForm.equipmentId = d.equipmentId
    editForm.equipmentName = d.equipmentName
    editForm.maxQuantity = 9999
    editForm.borrowQuantity = d.borrowQuantity || 1
    editForm.expectStartTime = d.expectStartTime
    editForm.expectEndTime = d.expectEndTime
    editForm.purpose = d.purpose || ''
    editVisible.value = true
  } catch (e) {}
}

async function saveEdit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const { id, equipmentName, maxQuantity, ...payload } = editForm
    await updateApplication(id, payload)
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } catch (e) {
  } finally {
    saving.value = false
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

/* 操作列：按钮等距对齐，不折行错位 */
.ops-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}
.ops-cell :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>