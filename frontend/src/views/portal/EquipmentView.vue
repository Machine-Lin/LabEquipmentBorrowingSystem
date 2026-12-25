<template>
  <div class="equipment-view">
    <el-card shadow="never">
      <el-form inline :model="query" @submit.prevent>
        <el-form-item label="设备名称">
          <el-input
            v-model="query.name"
            placeholder="请输入设备名称"
            clearable
            style="width: 180px"
            @clear="search"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item label="分类">
          <el-select
            v-model="query.categoryId"
            placeholder="全部分类"
            clearable
            style="width: 160px"
            @change="search"
          >
            <el-option
              v-for="c in categories"
              :key="c.id"
              :label="c.categoryName"
              :value="c.id"
            />
            <template v-for="child in allChildren" :key="'c' + child.id">
              <el-option :label="'　' + child.categoryName" :value="child.id" />
            </template>
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="query.status"
            placeholder="全部状态"
            clearable
            style="width: 160px"
            @change="search"
          >
            <el-option
              v-for="(v, k) in EQUIPMENT_STATUS"
              :key="k"
              :label="v.label"
              :value="k"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="存放位置">
          <el-input
            v-model="query.location"
            placeholder="如：A栋301"
            clearable
            style="width: 160px"
            @clear="search"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column label="设备名称" min-width="160">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openDetail(row.id)">
              {{ row.name }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column prop="equipmentNo" label="设备编号" width="140" />
        <el-table-column prop="model" label="型号" width="120" />
        <el-table-column prop="brand" label="品牌" width="110" />
        <el-table-column prop="location" label="存放位置" width="110" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(EQUIPMENT_STATUS, row.status)" size="small">
              {{ statusLabel(EQUIPMENT_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="库存情况" width="170" align="center">
          <template #default="{ row }">
            <div class="stock-info">
              <div>
                可借
                <span :style="{ color: row.availableQuantity > 0 ? '#34775b' : '#d83b4b', fontWeight: 600 }">
                  {{ row.availableQuantity ?? row.stockQuantity }}
                </span>
                / {{ row.stockQuantity }}
              </div>
              <div v-if="(row.borrowingQuantity ?? 0) > 0" class="stock-sub">借用中 {{ row.borrowingQuantity }}</div>
              <div v-if="(row.returnVerifyQuantity ?? 0) > 0" class="stock-sub warn">归还待核验 {{ row.returnVerifyQuantity }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" @click="openDetail(row.id)">详情</el-button>
            <el-button
              v-if="canBorrow(row)"
              size="small"
              type="success"
              @click="openApply(row)"
            >
              借用
            </el-button>
            <el-button
              v-if="canUrgent(row)"
              size="small"
              type="warning"
              @click="openApplyUrgent(row)"
            >
              急用
            </el-button>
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

    <!-- 设备详情 -->
    <el-dialog v-model="detailVisible" title="设备详情" width="640px">
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="设备名称">{{ detail.name }}</el-descriptions-item>
        <el-descriptions-item label="设备编号">{{ detail.equipmentNo }}</el-descriptions-item>
        <el-descriptions-item label="型号">{{ detail.model }}</el-descriptions-item>
        <el-descriptions-item label="品牌">{{ detail.brand }}</el-descriptions-item>
        <el-descriptions-item label="序列号">{{ detail.serialNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="分类">
          {{ categoryName(detail.categoryId) }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(EQUIPMENT_STATUS, detail.status)" size="small">
            {{ statusLabel(EQUIPMENT_STATUS, detail.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="库存情况">
          {{ detail.availableQuantity }} / {{ detail.stockQuantity }}
          <span v-if="(detail.borrowingQuantity ?? 0) > 0">（借用中 {{ detail.borrowingQuantity }}</span>
          <span v-if="(detail.returnVerifyQuantity ?? 0) > 0">、待核验 {{ detail.returnVerifyQuantity }}</span>
          <span v-if="(detail.borrowingQuantity ?? 0) > 0 || (detail.returnVerifyQuantity ?? 0) > 0">）</span>
        </el-descriptions-item>
        <el-descriptions-item label="存放位置">{{ detail.location }}</el-descriptions-item>
        <el-descriptions-item label="购置日期">{{ detail.purchaseDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="价格">￥{{ detail.price || '-' }}</el-descriptions-item>
        <el-descriptions-item label="备注">
          <span style="white-space: pre-wrap">{{ detail.remark || '-' }}</span>
        </el-descriptions-item>
      </el-descriptions>
      <el-image
        v-if="detail && detail.imageUrl"
        :src="detail.imageUrl"
        fit="contain"
        style="width: 100%; margin-top: 12px; max-height: 260px"
      />
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button
          v-if="detail && canBorrow(detail)"
          type="primary"
          @click="detailVisible = false; openApplyFromDetail(detail)"
        >
          申请借用
        </el-button>
        <el-button
          v-if="detail && canUrgent(detail)"
          type="warning"
          @click="detailVisible = false; openApplyUrgent(detail)"
        >
          急用申请
        </el-button>
      </template>
    </el-dialog>

    <!-- 借用申请 -->
    <el-dialog v-model="applyVisible" :title="urgentMode ? '急用借用申请' : '申请借用设备'" width="520px" destroy-on-close>
      <el-alert
        v-if="urgentMode"
        type="warning"
        :closable="false"
        show-icon
        title="该设备全部处于归还待核验状态，无在库可用库存。提交后将由 AI 结合您的信用分与借用人归还描述进行归还核验，核验通过后自动释放设备并进入借用审核。"
        style="margin-bottom: 12px"
      />
      <el-form ref="applyFormRef" :model="applyForm" :rules="applyRules" label-width="100px">
        <el-form-item label="设备">
          <el-input
            :model-value="(applyForm.equipmentName || '') + (urgentMode ? '（归还待核验 ' + applyForm.availableQuantity + '）' : '（可借 ' + applyForm.availableQuantity + '）')"
            disabled
          />
        </el-form-item>
        <el-form-item label="借用数量" prop="borrowQuantity">
          <el-input-number
            v-model="applyForm.borrowQuantity"
            :min="1"
            :max="applyForm.availableQuantity || 1"
          />
        </el-form-item>
        <el-form-item label="开始时间" prop="expectStartTime">
          <el-date-picker
            v-model="applyForm.expectStartTime"
            type="datetime"
            placeholder="选择开始时间"
            style="width: 100%"
            value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="结束时间" prop="expectEndTime">
          <el-date-picker
            v-model="applyForm.expectEndTime"
            type="datetime"
            placeholder="选择归还时间"
            style="width: 100%"
            value-format="YYYY-MM-DD HH:mm:ss"
            :disabled-date="disabledEndDate"
          />
        </el-form-item>
        <el-form-item label="用途" prop="purpose">
          <el-input v-model="applyForm.purpose" type="textarea" :rows="3" placeholder="请填写借用用途" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">
          {{ urgentMode ? '急用申请' : '提交申请' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getEquipmentPage, getEquipmentDetail } from '@/api/equipment'
import { getCategoryTree } from '@/api/equipment'
import { createApplication, submitApplication, urgentApply, getBorrowRule } from '@/api/application'
import { EQUIPMENT_STATUS, statusLabel, statusType } from '@/constants/status'
import { cleanParams } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({
  page: 1,
  size: 10,
  name: '',
  categoryId: undefined,
  status: '',
  location: ''
})

const categories = ref([])
const allChildren = ref([])
const categoryMap = ref({})

async function loadCategories() {
  try {
    const res = await getCategoryTree()
    categories.value = res.data || []
    const map = {}
    const children = []
    const walk = (nodes) => {
      nodes.forEach((n) => {
        map[n.id] = n.categoryName
        if (n.children && n.children.length) {
          children.push(...n.children)
          n.children.forEach((c) => walk([c]))
        }
      })
    }
    walk(categories.value)
    allChildren.value = children
    categoryMap.value = map
  } catch (e) {
  }
}

function categoryName(id) {
  return categoryMap.value[id] || '-'
}

async function load() {
  loading.value = true
  try {
    const res = await getEquipmentPage(cleanParams(query))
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

async function loadBorrowRule() {
  try {
    const res = await getBorrowRule()
    if (res.data && res.data.maxBorrowDays) {
      maxBorrowDays.value = res.data.maxBorrowDays
    }
  } catch (e) {}
}

const route = useRoute()

onMounted(async () => {
  loadCategories()
  load()
  loadBorrowRule()
  // 详情页跳转自动打开申请弹窗（applyId：普通借用；urgentId：急用申请）
  const urgentId = route.query.urgentId
  const applyId = route.query.applyId
  if (urgentId) {
    try {
      const res = await getEquipmentDetail(urgentId)
      if (res.data) openApplyUrgent(res.data)
    } catch (e) {}
  } else if (applyId) {
    try {
      const res = await getEquipmentDetail(applyId)
      if (res.data) openApplyFromDetail(res.data)
    } catch (e) {}
  }
})

// ---- 详情 ----
const detailVisible = ref(false)
const detail = ref(null)
async function openDetail(id) {
  try {
    const res = await getEquipmentDetail(id)
    detail.value = res.data
    detailVisible.value = true
  } catch (e) {}
}

// ---- 借用申请 ----
const applyVisible = ref(false)
const applyFormRef = ref()
const submitting = ref(false)
const urgentMode = ref(false)
const applyForm = reactive({
  equipmentId: null,
  equipmentName: '',
  availableQuantity: 0,
  borrowQuantity: 1,
  expectStartTime: '',
  expectEndTime: '',
  purpose: ''
})

// 最长借用天数（从后端借用规则获取，默认 14）
const maxBorrowDays = ref(14)

// "YYYY-MM-DD HH:mm:ss" -> Date（本地时区）
function parseDateTime(str) {
  if (!str) return null
  return new Date(str.replace(' ', 'T'))
}

// 结束时间：禁用晚于「开始时间 + 最长借用天数」的日期，使最长可用区间保持可选中
function disabledEndDate(date) {
  const start = parseDateTime(applyForm.expectStartTime)
  if (!start) return false
  const lastAllowed = new Date(start.getTime())
  lastAllowed.setDate(lastAllowed.getDate() + maxBorrowDays.value)
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  const la = new Date(lastAllowed.getFullYear(), lastAllowed.getMonth(), lastAllowed.getDate())
  return d.getTime() > la.getTime()
}

// 结束时间校验：精确到时分秒，超出「开始时间 + 最长借用天数」时提示
function validateEndTime(rule, value, callback) {
  if (!value) {
    callback(new Error('请选择归还时间'))
    return
  }
  const start = parseDateTime(applyForm.expectStartTime)
  const end = parseDateTime(value)
  if (start && end) {
    const maxEnd = new Date(start.getTime())
    maxEnd.setDate(maxEnd.getDate() + maxBorrowDays.value)
    if (end.getTime() > maxEnd.getTime()) {
      callback(new Error(`借用时长不能超过 ${maxBorrowDays.value} 天`))
      return
    }
  }
  callback()
}

const applyRules = {
  borrowQuantity: [{ required: true, message: '请输入借用数量', trigger: 'change' }],
  expectStartTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  expectEndTime: [
    { required: true, message: '请选择归还时间', trigger: 'change' },
    { validator: validateEndTime, trigger: 'change' }
  ],
  purpose: [{ required: true, message: '请填写借用用途', trigger: 'blur' }]
}

// 开始时间变化后，重新校验结束时间是否超限
watch(() => applyForm.expectStartTime, () => {
  if (applyForm.expectEndTime) {
    applyFormRef.value?.validateField('expectEndTime').catch(() => {})
  }
})

function openApply(row) {
  urgentMode.value = false
  applyForm.equipmentId = row.id
  applyForm.equipmentName = row.name
  applyForm.availableQuantity = row.availableQuantity ?? row.stockQuantity
  applyForm.borrowQuantity = 1
  applyForm.expectStartTime = ''
  applyForm.expectEndTime = ''
  applyForm.purpose = ''
  applyVisible.value = true
}

// 可借判定：可借数量 > 0 才可借；维修/维护/报废设备不可借
function canBorrow(item) {
  if (!item) return false
  const unavailable = ['SCRAPPED', 'REPAIRING', 'MAINTENANCE']
  if (unavailable.includes(item.status)) return false
  return (item.availableQuantity ?? item.stockQuantity) > 0
}

// 急用判定：无在库可用库存、无借用中记录，且存在归还待核验记录（设备全部处于归还待核验）
function canUrgent(item) {
  if (!item) return false
  const unavailable = ['SCRAPPED', 'REPAIRING', 'MAINTENANCE']
  if (unavailable.includes(item.status)) return false
  const available = item.availableQuantity ?? item.stockQuantity
  const borrowing = item.borrowingQuantity ?? 0
  const pending = item.returnVerifyQuantity ?? 0
  return available === 0 && pending > 0 && borrowing === 0
}

function openApplyFromDetail(d) {
  urgentMode.value = false
  applyForm.equipmentId = d.id
  applyForm.equipmentName = d.name
  applyForm.availableQuantity = d.availableQuantity ?? d.stockQuantity
  applyForm.borrowQuantity = 1
  applyForm.expectStartTime = ''
  applyForm.expectEndTime = ''
  applyForm.purpose = ''
  applyVisible.value = true
}

function openApplyUrgent(row) {
  urgentMode.value = true
  applyForm.equipmentId = row.id
  applyForm.equipmentName = row.name
  applyForm.availableQuantity = row.returnVerifyQuantity ?? 1
  applyForm.borrowQuantity = 1
  applyForm.expectStartTime = ''
  applyForm.expectEndTime = ''
  applyForm.purpose = ''
  applyVisible.value = true
}

async function submitApply() {
  await applyFormRef.value.validate()
  submitting.value = true
  try {
    const { equipmentName, availableQuantity, ...payload } = applyForm
    if (urgentMode.value) {
      const res = await urgentApply(payload)
      if (res.data && res.data.status === 'APPROVED') {
        ElMessage.success('急用核验通过，借用申请已自动审批通过')
      } else {
        ElMessage.success('急用核验通过，借用申请已提交，等待管理员审批')
      }
    } else {
      const res = await createApplication(payload)
      // 提交申请（草稿 -> 待审批）
      await submitApplication(res.data.id)
      ElMessage.success('申请已提交，等待管理员审批')
    }
    applyVisible.value = false
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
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

.stock-info {
  font-size: 13px;
  line-height: 1.6;
}

.stock-sub {
  font-size: 12px;
  color: #777f7b;
}

.stock-sub.warn {
  color: #95651d;
}
</style>