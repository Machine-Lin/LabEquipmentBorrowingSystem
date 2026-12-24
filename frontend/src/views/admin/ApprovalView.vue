<template>
  <div class="approval-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="申请编号/用途" clearable style="width: 180px" @keyup.enter="search" @clear="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px" @change="search">
            <el-option v-for="(v, k) in APPLICATION_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="applicationNo" label="申请编号" width="160" />
        <el-table-column prop="userName" label="申请人" width="100" />
        <el-table-column prop="equipmentName" label="设备名称" min-width="130" />
        <el-table-column prop="borrowQuantity" label="数量" width="70" align="center" />
        <el-table-column prop="expectStartTime" label="开始时间" width="160" />
        <el-table-column prop="expectEndTime" label="归还时间" width="160" />
        <el-table-column label="状态" width="140">
          <template #default="{ row }">
            <el-tag :type="statusType(APPLICATION_STATUS, row.status)" size="small">
              {{ statusLabel(APPLICATION_STATUS, row.status) }}
            </el-tag>
            <el-tag v-if="row.approveSource === 'AI'" type="primary" effect="plain" size="small" class="ai-tag">AI 审批</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <div class="action-cell">
              <el-button v-if="row.status === 'PENDING'" size="small" type="primary" @click="openDetail(row)">审批</el-button>
              <el-button v-if="row.approveSource === 'AI' && !row.certifyTime" size="small" type="warning" @click="openCertify(row)">认定</el-button>
              <el-button v-if="row.status !== 'PENDING'" size="small" @click="openDetail(row)">查看</el-button>
              <el-button size="small" @click="openLogs(row)">日志</el-button>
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

    <!-- 审批对话框 -->
    <el-dialog v-model="detailVisible" title="申请审批" width="680px" destroy-on-close>
      <el-descriptions v-if="detail" :column="2" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="申请编号">{{ detail.applicationNo }}</el-descriptions-item>
        <el-descriptions-item label="申请人">{{ detail.userName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="设备名称">{{ detail.equipmentName }}</el-descriptions-item>
        <el-descriptions-item label="借用数量">{{ detail.borrowQuantity }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ detail.expectStartTime }}</el-descriptions-item>
        <el-descriptions-item label="归还时间">{{ detail.expectEndTime }}</el-descriptions-item>
        <el-descriptions-item label="用途" :span="2">{{ detail.purpose || '-' }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ detail.createTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <el-tag :type="statusType(APPLICATION_STATUS, detail.status)" size="small">
            {{ statusLabel(APPLICATION_STATUS, detail.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.approveSource" label="审批来源" :span="2">
          <el-tag v-if="detail.approveSource === 'AI'" type="primary" effect="plain" size="small">AI 审批</el-tag>
          <span v-else>人工审批</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.approveTime" label="审批通过时间" :span="2">{{ detail.approveTime }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.approveRemark" label="审批意见" :span="2">{{ detail.approveRemark }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.certifyTime" label="认定时间" :span="2">{{ detail.certifyTime }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.certifyRemark" label="认定意见" :span="2">{{ detail.certifyRemark }}</el-descriptions-item>
      </el-descriptions>

      <el-form v-if="detail && detail.status === 'PENDING'" label-width="90px">
        <el-form-item label="AI 审批建议">
          <div class="ai-suggestion-box">
            <el-input
              v-model="aiSuggestion"
              type="textarea"
              :rows="6"
              readonly
              placeholder="点击下方按钮，基于申请人信用、逾期记录与设备占用情况生成智能审批建议"
            />
            <el-button
              type="primary"
              plain
              size="small"
              class="ai-generate-btn"
              :loading="aiLoading"
              @click="generateAiSuggestion"
            >
              生成 AI 审批建议
            </el-button>
            <el-button
              v-if="aiSuggestion"
              type="success"
              plain
              size="small"
              class="ai-generate-btn"
              @click="fillAiSuggestion"
            >
              AI 意见
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="审批意见">
          <el-input
            v-model="approveForm.remark"
            type="textarea"
            :rows="3"
            placeholder="通过时可填写备注；驳回时必须填写驳回原因"
          />
        </el-form-item>
        <el-alert
          type="info"
          :closable="false"
          title="审批通过与出库发放合并执行：审批通过后将自动扣减库存并生成借用记录，无需再次发放。"
          style="margin-bottom: 12px"
        />
      </el-form>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <template v-if="detail && detail.status === 'PENDING'">
          <el-button type="danger" :loading="approving" @click="approve(false)">驳回</el-button>
          <el-button type="primary" :loading="approving" @click="approve(true)">通过审批</el-button>
        </template>
      </template>
    </el-dialog>

    <!-- AI 审批认定对话框 -->
    <el-dialog v-model="certifyVisible" title="认定 AI 审批" width="480px" destroy-on-close>
      <el-alert
        type="info"
        :closable="false"
        title="该申请已由 AI 自动审批通过并生成借用记录，请您复核认定。认定后将记录留痕。"
        style="margin-bottom: 16px"
      />
      <el-descriptions v-if="certifyTarget" :column="2" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="申请编号">{{ certifyTarget.applicationNo }}</el-descriptions-item>
        <el-descriptions-item label="申请人">{{ certifyTarget.userName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="设备名称" :span="2">{{ certifyTarget.equipmentName }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="80px">
        <el-form-item label="认定意见">
          <el-input v-model="certifyForm.remark" type="textarea" :rows="3" placeholder="可选，填写认定意见" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="certifyVisible = false">取消</el-button>
        <el-button type="primary" :loading="certifying" @click="submitCertify">确认认定</el-button>
      </template>
    </el-dialog>

    <!-- 审批日志留痕对话框 -->
    <el-dialog v-model="logsVisible" title="审批日志留痕" width="760px">
      <el-table :data="logs" v-loading="logsLoading" size="small" border>
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column label="操作人" width="120">
          <template #default="{ row }">{{ row.operatorName || '系统' }}</template>
        </el-table-column>
        <el-table-column label="操作类型" width="130">
          <template #default="{ row }">{{ OPERATION_TYPE[row.operationType] || row.operationType }}</template>
        </el-table-column>
        <el-table-column prop="detail" label="详情" min-width="200" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="!logsLoading && logs.length === 0" description="暂无日志" :image-size="60" />
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminApplications, approveApplication, rejectApplication, getAiSuggestion, getAiOpinion, certifyAiApproval } from '@/api/application'
import { getLogPage } from '@/api/system'
import { APPLICATION_STATUS, OPERATION_TYPE, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, status: '', keyword: '' })

async function load() {
  loading.value = true
  try {
    const res = await getAdminApplications(cleanParams(query))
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
const approving = ref(false)
const approveForm = reactive({ remark: '' })
const aiSuggestion = ref('')
const aiLoading = ref(false)
const aiOpinionLoading = ref(false)

// 管理员侧无独立详情接口，列表已含审批所需全量字段，直接使用行数据
function openDetail(row) {
  detail.value = row
  approveForm.remark = ''
  aiSuggestion.value = row.summary || ''
  detailVisible.value = true
}

async function generateAiSuggestion() {
  if (!detail.value) return
  aiLoading.value = true
  try {
    const res = await getAiSuggestion(detail.value.id)
    aiSuggestion.value = res.data && res.data.suggestion ? res.data.suggestion : ''
    detail.value.summary = aiSuggestion.value
  } catch (e) {
  } finally {
    aiLoading.value = false
  }
}

async function fillAiSuggestion() {
  if (!detail.value || !aiSuggestion.value) return
  aiOpinionLoading.value = true
  try {
    const res = await getAiOpinion(detail.value.id)
    approveForm.remark = res.data && res.data.opinion ? res.data.opinion : ''
  } catch (e) {
  } finally {
    aiOpinionLoading.value = false
  }
}

async function approve(pass) {
  approving.value = true
  try {
    if (pass) {
      const res = await approveApplication(detail.value.id, { approveRemark: approveForm.remark })
      ElMessage.success(
        res.data && res.data.borrowRecordId
          ? '审批通过，借用记录已生成'
          : '审批通过'
      )
    } else {
      await rejectApplication(detail.value.id, { approveRemark: approveForm.remark })
      ElMessage.success('已驳回')
    }
    detailVisible.value = false
    load()
  } catch (e) {
  } finally {
    approving.value = false
  }
}

const certifyVisible = ref(false)
const certifying = ref(false)
const certifyTarget = ref(null)
const certifyForm = reactive({ remark: '' })

function openCertify(row) {
  certifyTarget.value = row
  certifyForm.remark = ''
  certifyVisible.value = true
}

async function submitCertify() {
  if (!certifyTarget.value) return
  certifying.value = true
  try {
    await certifyAiApproval(certifyTarget.value.id, { certifyRemark: certifyForm.remark })
    ElMessage.success('已认定 AI 审批结果')
    certifyVisible.value = false
    load()
  } catch (e) {
  } finally {
    certifying.value = false
  }
}

const logsVisible = ref(false)
const logsLoading = ref(false)
const logs = ref([])

async function openLogs(row) {
  logsVisible.value = true
  logsLoading.value = true
  logs.value = []
  try {
    const res = await getLogPage({ targetType: 'BORROW_APPLICATION', targetId: row.id, page: 1, size: 50 })
    logs.value = res.data.list || []
  } catch (e) {
  } finally {
    logsLoading.value = false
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
.ai-suggestion-box {
  width: 100%;
}
.ai-generate-btn {
  margin-top: 8px;
}
.ai-tag {
  margin-left: 4px;
}
.action-cell {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.action-cell :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>