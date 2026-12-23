<template>
  <div class="admin-equipment">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="名称/编号/品牌" clearable style="width: 180px" @keyup.enter="search" @clear="search" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.categoryId" placeholder="全部" clearable style="width: 140px" @change="search">
            <el-option v-for="c in categoryOptions" :key="c.id" :label="c.categoryName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px" @change="search">
            <el-option v-for="(v, k) in EQUIPMENT_STATUS" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
          <el-button type="success" @click="openEdit()">新增设备</el-button>
          <el-button @click="openImport">批量导入</el-button>
          <el-button @click="handleExport">导出台账</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="equipmentNo" label="设备编号" width="130" />
        <el-table-column prop="name" label="设备名称" min-width="130" />
        <el-table-column prop="model" label="型号" width="100" />
        <el-table-column prop="brand" label="品牌" width="100" />
        <el-table-column label="分类" width="110">
          <template #default="{ row }">{{ categoryName(row.categoryId) }}</template>
        </el-table-column>
        <el-table-column prop="stockQuantity" label="库存" width="70" align="center" />
        <el-table-column prop="location" label="位置" width="100" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(EQUIPMENT_STATUS, row.status)" size="small">
              {{ statusLabel(EQUIPMENT_STATUS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <div class="action-cell">
              <el-button size="small" @click="openEdit(row)">编辑</el-button>
              <el-button
                v-if="row.status === 'IN_STOCK'"
                size="small"
                type="warning"
                @click="openRepair(row)"
              >
                报修
              </el-button>
              <el-dropdown size="small" @command="(cmd) => handleDelete(row, cmd)">
                <el-button size="small" type="danger" plain>删除<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="delete">删除</el-dropdown-item>
                    <el-dropdown-item command="scrap">报废</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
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

    <!-- 新增/编辑 -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑设备' : '新增设备'" width="680px" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="设备编号" prop="equipmentNo">
              <el-input v-model="editForm.equipmentNo" :disabled="!!editForm.id" placeholder="如 EQ-2026-001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备名称" prop="name">
              <el-input v-model="editForm.name" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="型号" prop="model">
              <el-input v-model="editForm.model" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品牌" prop="brand">
              <el-input v-model="editForm.brand" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分类" prop="categoryId">
              <el-select v-model="editForm.categoryId" placeholder="请选择分类" style="width: 100%">
                <el-option v-for="c in categoryOptions" :key="c.id" :label="c.categoryName" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="序列号">
              <el-input v-model="editForm.serialNo" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="购置日期">
              <el-date-picker v-model="editForm.purchaseDate" type="date" style="width: 100%" value-format="YYYY-MM-DD" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="价格">
              <el-input-number v-model="editForm.price" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-select v-model="editForm.status" style="width: 100%">
                <el-option v-for="(v, k) in EQUIPMENT_STATUS" :key="k" :label="v.label" :value="k" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="库存" prop="stockQuantity">
              <el-input-number v-model="editForm.stockQuantity" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="存放位置">
              <el-input v-model="editForm.location" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="图片URL">
              <el-input v-model="editForm.imageUrl" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="editForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 批量导入 -->
    <el-dialog v-model="importVisible" title="批量导入设备" width="560px" destroy-on-close>
      <el-alert
        type="info"
        :closable="false"
        title="当前实现为在线表单批量添加，支持一次添加多台设备。"
        style="margin-bottom: 12px"
      />
      <el-form v-for="(item, idx) in importItems" :key="idx">
        <el-row :gutter="8" :style="{ marginBottom: '8px' }">
          <el-col :span="7"><el-input v-model="item.equipmentNo" placeholder="设备编号" /></el-col>
          <el-col :span="8"><el-input v-model="item.name" placeholder="设备名称" /></el-col>
          <el-col :span="5"><el-input v-model="item.model" placeholder="型号" /></el-col>
          <el-col :span="3">
            <el-button type="danger" :icon="Delete" circle @click="importItems.splice(idx, 1)" />
          </el-col>
        </el-row>
      </el-form>
      <el-button @click="importItems.push({ equipmentNo: '', name: '', model: '' })">+ 添加一行</el-button>
      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="submitImport">导入</el-button>
      </template>
    </el-dialog>

    <!-- 报修 -->
    <el-dialog v-model="repairVisible" title="报修登记" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="设备">
          <el-input :model-value="repairForm.equipmentName" disabled />
        </el-form-item>
        <el-form-item label="故障原因">
          <el-input v-model="repairForm.reason" type="textarea" :rows="3" placeholder="请描述故障原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="repairVisible = false">取消</el-button>
        <el-button type="primary" :loading="repairing" @click="submitRepair">提交报修</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import {
  getCategoryTree,
  getEquipmentPage,
  createEquipment,
  updateEquipment,
  deleteEquipment,
  importEquipment,
  exportEquipment,
  createRepair
} from '@/api/equipment'
import { EQUIPMENT_STATUS, statusLabel, statusType } from '@/constants/status'
import { cleanParams, downloadBlob } from '@/utils'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, keyword: '', categoryId: undefined, status: '' })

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
onMounted(() => {
  loadCategories()
  load()
})

// 分类
const categoryOptions = ref([])
const categoryMap = ref({})
async function loadCategories() {
  try {
    const res = await getCategoryTree()
    categoryOptions.value = res.data || []
    const map = {}
    const walk = (nodes) => {
      nodes.forEach((n) => {
        map[n.id] = n.categoryName
        if (n.children && n.children.length) walk(n.children)
      })
    }
    walk(categoryOptions.value)
    categoryMap.value = map
  } catch (e) {}
}
function categoryName(id) {
  return categoryMap.value[id] || '-'
}

// 新增/编辑
const editVisible = ref(false)
const editFormRef = ref()
const saving = ref(false)
const editForm = reactive({
  id: null,
  equipmentNo: '',
  name: '',
  model: '',
  brand: '',
  categoryId: undefined,
  serialNo: '',
  purchaseDate: '',
  price: 0,
  status: 'IN_STOCK',
  stockQuantity: 1,
  location: '',
  imageUrl: '',
  remark: ''
})
const editRules = {
  equipmentNo: [{ required: true, message: '请输入设备编号', trigger: 'blur' }],
  name: [{ required: true, message: '请输入设备名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

function openEdit(row) {
  Object.assign(editForm, {
    id: row ? row.id : null,
    equipmentNo: row ? row.equipmentNo : '',
    name: row ? row.name : '',
    model: row ? row.model || '' : '',
    brand: row ? row.brand || '' : '',
    categoryId: row ? row.categoryId : undefined,
    serialNo: row ? row.serialNo || '' : '',
    purchaseDate: row ? row.purchaseDate || '' : '',
    price: row ? row.price || 0 : 0,
    status: row ? row.status : 'IN_STOCK',
    stockQuantity: row ? row.stockQuantity : 1,
    location: row ? row.location || '' : '',
    imageUrl: row ? row.imageUrl || '' : '',
    remark: row ? row.remark || '' : ''
  })
  editVisible.value = true
}

async function saveEdit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const payload = { ...editForm }
    delete payload.id
    if (editForm.id) {
      await updateEquipment(editForm.id, payload)
    } else {
      await createEquipment(payload)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } catch (e) {
  } finally {
    saving.value = false
  }
}

// 删除/报废
async function handleDelete(row, type) {
  const label = type === 'scrap' ? '报废' : '删除'
  await ElMessageBox.confirm(
    `确认${label}设备「${row.name}」吗？${type === 'scrap' ? '报废后设备不可再借用。' : '删除后不可恢复。'}`,
    '提示',
    { type: 'warning' }
  )
  await deleteEquipment(row.id, type)
  ElMessage.success(`${label}成功`)
  load()
}

// 导出
async function handleExport() {
  const res = await exportEquipment(cleanParams(query))
  downloadBlob(res, '设备台账.csv')
}

// 导入
const importVisible = ref(false)
const importItems = ref([{ equipmentNo: '', name: '', model: '' }])
const importing = ref(false)
function openImport() {
  importItems.value = [{ equipmentNo: '', name: '', model: '' }]
  importVisible.value = true
}
async function submitImport() {
  const valid = importItems.value.filter((i) => i.equipmentNo && i.name)
  if (valid.length === 0) {
    ElMessage.warning('请至少填写一行设备编号和名称')
    return
  }
  importing.value = true
  try {
    const res = await importEquipment(valid)
    const msg = `导入完成：成功 ${res.data.successCount} 台，失败 ${res.data.failCount} 台`
    if (res.data.errors && res.data.errors.length) {
      ElMessageBox.alert(msg + '\n' + res.data.errors.join('；'))
    } else {
      ElMessage.success(msg)
    }
    importVisible.value = false
    load()
  } catch (e) {
  } finally {
    importing.value = false
  }
}

// 报修
const repairVisible = ref(false)
const repairing = ref(false)
const repairForm = reactive({ equipmentId: null, equipmentName: '', reason: '' })
function openRepair(row) {
  repairForm.equipmentId = row.id
  repairForm.equipmentName = row.name
  repairForm.reason = ''
  repairVisible.value = true
}
async function submitRepair() {
  if (!repairForm.reason) {
    ElMessage.warning('请填写故障原因')
    return
  }
  repairing.value = true
  try {
    await createRepair({ equipmentId: repairForm.equipmentId, reason: repairForm.reason })
    ElMessage.success('报修登记成功，设备已转入维修中')
    repairVisible.value = false
    load()
  } catch (e) {
  } finally {
    repairing.value = false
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
.action-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.action-cell :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>