<template>
  <div class="records-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="search">
            <el-option v-for="(v, k) in RECORD_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否逾期">
          <el-select v-model="query.isOverdue" placeholder="全部" clearable style="width: 120px" @change="search">
            <el-option label="已逾期" :value="1" />
            <el-option label="未逾期" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="equipmentName" label="设备名称" min-width="140" />
        <el-table-column prop="borrowQuantity" label="数量" width="70" align="center" />
        <el-table-column prop="borrowedTime" label="借出时间" width="160" />
        <el-table-column prop="expectReturnTime" label="应还时间" width="160" />
        <el-table-column prop="actualReturnTime" label="实际归还" width="160">
          <template #default="{ row }">{{ row.actualReturnTime || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="140">
          <template #default="{ row }">
            <div class="status-cell">
              <el-tag :type="statusType(RECORD_STATUS, row.status)" size="small">
                {{ statusLabel(RECORD_STATUS, row.status) }}
              </el-tag>
              <el-tag v-if="row.isOverdue == 1" type="danger" size="small">逾期</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <div class="ops-cell">
              <el-button size="small" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="row.status === 'BORROWING'"
                size="small"
                type="success"
                @click="openReturn(row)"
              >
                归还登记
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

    <!-- 归还登记 -->
    <el-dialog v-model="returnVisible" title="归还登记" width="480px" destroy-on-close>
      <el-alert
        type="info"
        :closable="false"
        title="归还登记后，记录将进入「归还待验核」，待管理员验核。"
        style="margin-bottom: 16px"
      />
      <el-form label-width="90px">
        <el-form-item label="设备名称">
          <el-input :model-value="currentRecord && currentRecord.equipmentName" disabled />
        </el-form-item>
        <el-form-item label="归还时间">
          <el-date-picker
            v-model="returnTime"
            type="datetime"
            placeholder="默认当前时间"
            style="width: 100%"
            value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="归还状态">
          <el-radio-group v-model="returnCondition">
            <el-radio value="OK">完好</el-radio>
            <el-radio value="DAMAGE">有破损</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="returnCondition === 'DAMAGE'" label="破损描述">
          <el-input
            v-model="returnConditionDesc"
            type="textarea"
            :rows="3"
            placeholder="请如实描述设备破损情况"
          />
        </el-form-item>
        <div class="return-tip">
          请如实填写归还状态，该声明将纳入信用分评定；若与管理员验核结果不符，将扣除信用分。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible = false">取消</el-button>
        <el-button type="primary" :loading="returning" @click="submitReturn">确认归还</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="借用记录详情" width="620px">
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="设备名称">{{ detail.equipmentName }}</el-descriptions-item>
        <el-descriptions-item label="借用数量">{{ detail.borrowQuantity }}</el-descriptions-item>
        <el-descriptions-item label="借出时间">{{ detail.borrowedTime }}</el-descriptions-item>
        <el-descriptions-item label="应还时间">{{ detail.expectReturnTime }}</el-descriptions-item>
        <el-descriptions-item label="实际归还">{{ detail.actualReturnTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(RECORD_STATUS, detail.status)" size="small">
            {{ statusLabel(RECORD_STATUS, detail.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="验核用户">{{ detail.verifyUserId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="验核时间">{{ detail.verifyTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="验核结果">
          {{ detail.verifyResult || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="验核备注">
          {{ detail.verifyRemark || '-' }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMyRecords, getMyRecordDetail, registerReturn } from '@/api/record'
import { RECORD_STATUS, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, status: '', isOverdue: undefined })

async function load() {
  loading.value = true
  try {
    const res = await getMyRecords(cleanParams(query))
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

// 详情
const detailVisible = ref(false)
const detail = ref(null)
async function openDetail(row) {
  try {
    const res = await getMyRecordDetail(row.id)
    detail.value = res.data
    detailVisible.value = true
  } catch (e) {}
}

// 归还
const returnVisible = ref(false)
const returning = ref(false)
const returnTime = ref('')
const returnCondition = ref('OK')
const returnConditionDesc = ref('')
const currentRecord = ref(null)

function openReturn(row) {
  currentRecord.value = row
  returnTime.value = ''
  returnCondition.value = 'OK'
  returnConditionDesc.value = ''
  returnVisible.value = true
}

async function submitReturn() {
  if (returnCondition.value === 'DAMAGE' && !returnConditionDesc.value.trim()) {
    ElMessage.warning('请填写破损描述')
    return
  }
  const payload = { returnCondition: returnCondition.value }
  if (returnCondition.value === 'DAMAGE') {
    payload.returnConditionDesc = returnConditionDesc.value.trim()
  }
  if (returnTime.value) {
    payload.returnTime = returnTime.value
  }
  returning.value = true
  try {
    await registerReturn(currentRecord.value.id, payload)
    ElMessage.success('归还登记成功，等待管理员验核')
    returnVisible.value = false
    load()
  } catch (e) {
  } finally {
    returning.value = false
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

/* 状态列：标签水平排列，等距对齐，超宽自动换行到第二行 */
.status-cell {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
}

/* 操作列：按钮不被挤压折行错位 */
.ops-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}

/* 归还登记：诚实声明提示 */
.return-tip {
  font-size: 12px;
  color: #e6a23c;
  line-height: 1.5;
  padding-left: 90px;
}
</style>