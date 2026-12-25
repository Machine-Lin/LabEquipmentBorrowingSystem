<template>
  <div class="verify-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="借用人/设备名称" clearable style="width: 180px" @keyup.enter="search" @clear="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 150px" @change="search">
            <el-option v-for="(v, k) in RECORD_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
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
        <el-table-column prop="borrowQuantity" label="数量" width="70" align="center" />
        <el-table-column prop="borrowedTime" label="借出时间" width="160" />
        <el-table-column prop="expectReturnTime" label="应还时间" width="160" />
        <el-table-column prop="actualReturnTime" label="登记归还" width="145">
          <template #default="{ row }">{{ row.actualReturnTime || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(RECORD_STATUS, row.status)" size="small">
              {{ statusLabel(RECORD_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'RETURN_VERIFY_PENDING'"
              size="small"
              type="primary"
              @click="openVerify(row)"
            >
              验核
            </el-button>
            <el-button v-else size="small" @click="openVerify(row)">查看</el-button>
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

    <!-- 验核 -->
    <el-dialog v-model="verifyVisible" :title="detail && detail.status === 'RETURN_VERIFY_PENDING' ? '归还验核' : '验核详情'" width="640px" destroy-on-close>
      <el-descriptions v-if="detail" :column="2" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="借用人">{{ detail.realName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="设备名称">{{ detail.equipmentName }}</el-descriptions-item>
        <el-descriptions-item label="借用数量">{{ detail.borrowQuantity }}</el-descriptions-item>
        <el-descriptions-item label="借出时间">{{ detail.borrowedTime }}</el-descriptions-item>
        <el-descriptions-item label="应还时间">{{ detail.expectReturnTime }}</el-descriptions-item>
        <el-descriptions-item label="登记归还">{{ detail.actualReturnTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="用户归还声明">
          <template v-if="detail.returnCondition === 'DAMAGE'">
            <el-tag type="warning" size="small">有破损</el-tag>
          </template>
          <template v-else-if="detail.returnCondition === 'OK'">
            <el-tag type="success" size="small">完好</el-tag>
          </template>
          <template v-else>-</template>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.returnCondition === 'DAMAGE'" label="破损描述" :span="2">
          {{ detail.returnConditionDesc || '-' }}
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.approveTime" label="审批通过时间">{{ detail.approveTime }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.approveSource" label="审批来源">
          <el-tag v-if="detail.approveSource === 'AI'" type="primary" effect="plain" size="small">AI 审批</el-tag>
          <span v-else>人工审批</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.verifySource" label="验核来源">
          <el-tag v-if="detail.verifySource === 'URGENT_AI'" type="warning" effect="dark" size="small">急用申请 AI 自动归还借出</el-tag>
          <el-tag v-else-if="detail.verifySource === 'MANUAL'" type="info" effect="plain" size="small">人工验核</el-tag>
          <span v-else>{{ detail.verifySource }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="当前状态">
          <el-tag :type="statusType(RECORD_STATUS, detail.status)" size="small">
            {{ statusLabel(RECORD_STATUS, detail.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.verifyResult && detail.verifyResult !== 'OK'" label="验核结果">
          <el-tag type="danger" size="small">{{ detail.verifyResult === 'DAMAGE' ? '损坏' : '丢失' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.verifyRemark" label="验核信息" :span="2">{{ detail.verifyRemark }}</el-descriptions-item>
      </el-descriptions>

      <!-- 信用分扣分记录 -->
      <div v-if="detail && detail.creditDeductions && detail.creditDeductions.length" class="deduction-block">
        <div class="deduction-title">信用分扣分记录</div>
        <el-table :data="detail.creditDeductions" size="small" border>
          <el-table-column label="扣分类型" width="130">
            <template #default="{ row }">
              <el-tag :type="DEDUCTION_TYPE[row.deductionType]?.type || 'info'" size="small">
                {{ DEDUCTION_TYPE[row.deductionType]?.label || row.deductionType }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="扣分" width="70" align="center">
            <template #default="{ row }">-{{ row.deductionScore }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
          <el-table-column prop="createTime" label="时间" width="160" />
        </el-table>
      </div>

      <el-form v-if="detail && detail.status === 'RETURN_VERIFY_PENDING'" label-width="100px">
        <el-form-item label="验核方式">
          <el-radio-group v-model="verifyForm.mode">
            <el-radio label="ok">验核通过</el-radio>
            <el-radio label="damage">损坏</el-radio>
            <el-radio label="lost">丢失</el-radio>
          </el-radio-group>
        </el-form-item>
        <template v-if="verifyForm.mode !== 'ok'">
          <el-form-item label="是否送修">
            <el-switch
              v-model="verifyForm.repairFlag"
              active-text="送修"
              inactive-text="报废"
              :active-value="true"
              :inactive-value="false"
            />
            <div class="form-tip" v-if="verifyForm.mode === 'lost'">丢失设备默认直接报废处理。</div>
          </el-form-item>
        </template>
        <el-form-item :label="verifyForm.mode === 'ok' ? '验核备注' : '异常说明'">
          <el-input v-model="verifyForm.remark" type="textarea" :rows="3" placeholder="如设备有损坏请注明原因" />
        </el-form-item>
        <el-alert v-if="verifyForm.mode !== 'ok'" type="warning" :closable="false" title="选择损坏/丢失将按异常验核处理，设备流转至维修或报废，请谨慎操作。" style="margin-bottom: 12px" />
      </el-form>

      <template #footer>
        <el-button v-if="detail && detail.applicationId" @click="openLogs">日志</el-button>
        <el-button @click="verifyVisible = false">关闭</el-button>
        <el-button
          v-if="detail && detail.status === 'RETURN_VERIFY_PENDING'"
          type="primary"
          :loading="verifying"
          @click="submitVerify"
        >
          提交验核
        </el-button>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminRecords, verifyReturn, abnormalReturn } from '@/api/record'
import { getLogPage } from '@/api/system'
import { RECORD_STATUS, OPERATION_TYPE, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

// 信用分扣分类型
const DEDUCTION_TYPE = {
  MISMATCH: { label: '失信·声明不符', type: 'warning' },
  DAMAGE: { label: '设备损坏', type: 'danger' },
  LOST: { label: '设备丢失', type: 'danger' }
}

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, status: '', keyword: '' })

async function load() {
  loading.value = true
  try {
    const res = await getAdminRecords(cleanParams(query))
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

const verifyVisible = ref(false)
const detail = ref(null)
const verifyForm = reactive({ mode: 'ok', remark: '', repairFlag: true })
const verifying = ref(false)

// 后台无独立记录详情接口，列表已含验核字段，直接使用行数据
function openVerify(row) {
  detail.value = row
  verifyForm.mode = 'ok'
  verifyForm.remark = ''
  verifyForm.repairFlag = true
  verifyVisible.value = true
}

async function submitVerify() {
  if (verifyForm.mode !== 'ok' && !verifyForm.remark) {
    ElMessage.warning('请填写损坏/丢失异常说明')
    return
  }
  await ElMessageBox.confirm('确认提交本次验核结果吗？', '提示', { type: 'warning' })
  verifying.value = true
  try {
    if (verifyForm.mode === 'ok') {
      await verifyReturn(detail.value.id, { verifyResult: 'OK', verifyRemark: verifyForm.remark })
      ElMessage.success('验核通过，设备已归还')
    } else {
      await abnormalReturn(detail.value.id, {
        verifyResult: verifyForm.mode === 'damage' ? 'DAMAGE' : 'LOST',
        exceptionDesc: verifyForm.remark,
        repairFlag: verifyForm.repairFlag
      })
      ElMessage.success('异常验核已提交，已生成维修/报废单据')
    }
    verifyVisible.value = false
    load()
  } catch (e) {
  } finally {
    verifying.value = false
  }
}

// 审批日志留痕（按申请单查询）
const logsVisible = ref(false)
const logsLoading = ref(false)
const logs = ref([])

async function openLogs() {
  if (!detail.value || !detail.value.applicationId) return
  logsVisible.value = true
  logsLoading.value = true
  logs.value = []
  try {
    const res = await getLogPage({ targetType: 'BORROW_APPLICATION', targetId: detail.value.applicationId, page: 1, size: 50 })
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
.form-tip {
  font-size: 12px;
  color: #777f7b;
  margin-left: 8px;
}
.deduction-block {
  margin-bottom: 16px;
}
.deduction-title {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}
</style>