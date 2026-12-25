<template>
  <div class="users-view">
    <el-card shadow="never">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="账号/姓名" clearable style="width: 180px" @keyup.enter="search" @clear="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px" @change="search">
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.roleId" placeholder="全部" clearable style="width: 140px" @change="search">
            <el-option v-for="r in roleOptions" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon>&nbsp;查询</el-button>
          <el-button type="success" @click="openEdit()">新增用户</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="loginNo" label="学号/工号" width="130" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column prop="phone" label="手机号" width="120">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" min-width="140">
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" min-width="140">
          <template #default="{ row }">
            <el-tag v-for="code in row.roles" :key="code" size="small" style="margin-right: 4px">
              {{ roleName(code) }}
            </el-tag>
            <span v-if="!row.roles || row.roles.length === 0">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="信用分" width="100">
          <template #default="{ row }">
            <el-tooltip content="点击查看分数记录" placement="top">
              <el-tag
                :type="creditTagType(row.creditScore)"
                effect="plain"
                size="small"
                class="credit-clickable"
                @click="openCredit(row)"
              >
                {{ row.creditScore }}
              </el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="warning" @click="openAssignRoles(row)">分配角色</el-button>
            <el-button size="small" :type="row.status === 1 ? 'danger' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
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

    <!-- 新增/编辑 -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑用户' : '新增用户'" width="540px" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="90px">
        <el-form-item label="学号/工号" prop="loginNo">
          <el-input v-model="editForm.loginNo" :disabled="!!editForm.id" placeholder="请输入学号/工号" />
        </el-form-item>
        <el-form-item v-if="!editForm.id" label="初始密码" prop="password">
          <el-input v-model="editForm.password" type="password" show-password placeholder="请输入初始密码" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="editForm.realName" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="editForm.phone" placeholder="选填" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="editForm.email" placeholder="选填" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="editForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配角色 -->
    <el-dialog v-model="roleVisible" title="分配角色" width="460px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="用户">
          <el-input :model-value="roleForm.realName || ''" disabled />
        </el-form-item>
        <el-form-item label="角色">
          <el-checkbox-group v-model="roleForm.selectedRoleIds">
            <el-checkbox v-for="r in roleOptions" :key="r.id" :label="r.id">
              {{ r.roleName }}
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingRoles" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>

    <!-- 信用分记录 -->
    <el-dialog v-model="creditVisible" title="信用分记录" width="680px" destroy-on-close>
      <el-descriptions v-if="creditDetail" :column="4" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="用户">{{ creditUser ? creditUser.realName : '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前信用分">
          <el-tag :type="creditTagType(creditDetail.creditScore)" effect="plain" size="small">
            {{ creditDetail.creditScore }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="满分">{{ creditDetail.fullScore }}</el-descriptions-item>
        <el-descriptions-item label="有效扣分">{{ creditDetail.totalDeduct }}</el-descriptions-item>
        <el-descriptions-item label="已恢复扣分">
          <span :class="{ 'credit-restored': creditDetail.restoredDeduct > 0 }">
            {{ creditDetail.restoredDeduct || 0 }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="逾期扣分">{{ creditDetail.overdueDeduct }}</el-descriptions-item>
        <el-descriptions-item label="失信扣分">{{ creditDetail.mismatchDeduct }}</el-descriptions-item>
        <el-descriptions-item label="损坏扣分">{{ creditDetail.damageDeduct }}</el-descriptions-item>
        <el-descriptions-item label="丢失扣分">{{ creditDetail.lostDeduct }}</el-descriptions-item>
        <el-descriptions-item :label="`恢复周期（${creditDetail.restoreDays || 45}天）`" :span="4">
          违规扣分发生后 {{ creditDetail.restoreDays || 45 }} 天内无新违规，扣分自动恢复，违规记录仍保留。
        </el-descriptions-item>
      </el-descriptions>

      <div class="credit-records-title">扣分记录</div>
      <el-table v-if="creditRecords.length" :data="creditRecords" size="small" border max-height="320">
        <el-table-column label="类型" width="130">
          <template #default="{ row }">
            <el-tag :type="CREDIT_TYPE[row.deductionType]?.type || 'info'" size="small">
              {{ CREDIT_TYPE[row.deductionType]?.label || row.deductionType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="扣分" width="80" align="center">
          <template #default="{ row }">-{{ row.deductionScore }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.restored ? 'success' : 'danger'" size="small" effect="plain">
              {{ row.restored ? '已恢复' : '生效中' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createTime" label="时间" width="160">
          <template #default="{ row }">{{ row.createTime || '-' }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="暂无扣分记录" :image-size="60" />

      <template #footer>
        <el-button @click="creditVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getUserPage, createUser, updateUser, updateUserStatus, assignUserRoles, getRoleList, getUserCredit } from '@/api/user'
import { cleanParams } from '@/utils'

// 信用分扣分类型
const CREDIT_TYPE = {
  OVERDUE: { label: '逾期归还', type: 'warning' },
  MISMATCH: { label: '失信·声明不符', type: 'warning' },
  DAMAGE: { label: '设备损坏', type: 'danger' },
  LOST: { label: '设备丢失', type: 'danger' }
}

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, keyword: '', status: undefined, roleId: undefined })

async function load() {
  loading.value = true
  try {
    const res = await getUserPage(cleanParams(query))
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
  loadRoles()
  load()
})

// 角色选项
const roleOptions = ref([])
async function loadRoles() {
  try {
    const res = await getRoleList()
    roleOptions.value = res.data || []
  } catch (e) {}
}
function roleName(code) {
  const role = roleOptions.value.find((r) => r.roleCode === code)
  return role ? role.roleName : code
}
function creditTagType(score) {
  if (score == null) return 'info'
  if (score >= 80) return 'success'
  if (score >= 60) return 'warning'
  return 'danger'
}

// 信用分记录
const creditVisible = ref(false)
const creditUser = ref(null)
const creditDetail = ref(null)
const creditRecords = ref([])

async function openCredit(row) {
  creditVisible.value = true
  creditUser.value = row
  creditDetail.value = null
  creditRecords.value = []
  try {
    const res = await getUserCredit(row.id)
    creditDetail.value = res.data.detail || null
    creditRecords.value = res.data.records || []
  } catch (e) {
  }
}

// 新增/编辑
const editVisible = ref(false)
const editFormRef = ref()
const saving = ref(false)
const editForm = reactive({
  id: null,
  loginNo: '',
  password: '',
  realName: '',
  phone: '',
  email: '',
  status: 1
})
const editRules = {
  loginNo: [{ required: true, message: '请输入学号/工号', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入初始密码', trigger: 'blur' }]
}

function openEdit(row) {
  editForm.id = row ? row.id : null
  editForm.loginNo = row ? row.loginNo : ''
  editForm.password = ''
  editForm.realName = row ? row.realName : ''
  editForm.phone = row ? row.phone || '' : ''
  editForm.email = row ? row.email || '' : ''
  editForm.status = row ? row.status : 1
  editVisible.value = true
}

async function saveEdit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const payload = {
      realName: editForm.realName,
      phone: editForm.phone,
      email: editForm.email,
      status: editForm.status
    }
    if (editForm.id) {
      await updateUser(editForm.id, payload)
      ElMessage.success('保存成功')
    } else {
      await createUser({
        ...payload,
        loginNo: editForm.loginNo,
        password: editForm.password
      })
      ElMessage.success('新增成功')
    }
    editVisible.value = false
    load()
  } catch (e) {
  } finally {
    saving.value = false
  }
}

// 启用/禁用
async function toggleStatus(row) {
  const next = row.status === 1 ? 0 : 1
  await ElMessageBox.confirm(`确认${next === 1 ? '启用' : '禁用'}用户「${row.realName}」吗？`, '提示', {
    type: 'warning'
  })
  await updateUserStatus(row.id, next)
  ElMessage.success(next === 1 ? '已启用' : '已禁用')
  load()
}

// 分配角色
const roleVisible = ref(false)
const roleForm = reactive({ id: null, realName: '', selectedRoleIds: [] })
const savingRoles = ref(false)

function openAssignRoles(row) {
  roleForm.id = row.id
  roleForm.realName = row.realName
  // 列表返回角色编码，回填为对应角色 ID
  roleForm.selectedRoleIds = (row.roles || [])
    .map((code) => roleOptions.value.find((r) => r.roleCode === code))
    .filter(Boolean)
    .map((r) => r.id)
  roleVisible.value = true
}

async function saveRoles() {
  savingRoles.value = true
  try {
    await assignUserRoles(roleForm.id, roleForm.selectedRoleIds)
    ElMessage.success('角色分配成功')
    roleVisible.value = false
    load()
  } catch (e) {
  } finally {
    savingRoles.value = false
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
.credit-clickable {
  cursor: pointer;
}
.credit-records-title {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}
.credit-restored {
  color: #67c23a;
  font-weight: 600;
}
</style>