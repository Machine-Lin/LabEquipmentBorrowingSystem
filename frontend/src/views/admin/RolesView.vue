<template>
  <div class="roles-view">
    <el-card shadow="never">
      <template #header>
        <div class="card-header-row">
          <span>角色管理</span>
          <el-button type="primary" @click="openEdit()">新增角色</el-button>
        </div>
      </template>
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="roleCode" label="角色编码" width="150" />
        <el-table-column prop="roleName" label="角色名称" width="160" />
        <el-table-column prop="description" label="描述" min-width="180">
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="warning" @click="openPermission(row)">分配权限</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑角色 -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑角色' : '新增角色'" width="480px" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="80px">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="editForm.roleCode" :disabled="!!editForm.id" placeholder="如 STUDENT / TEACHER" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="editForm.roleName" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="editForm.description" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配权限 -->
    <el-dialog v-model="permissionVisible" title="分配权限" width="560px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item label="角色">
          <el-input :model-value="permissionForm.roleName || ''" disabled />
        </el-form-item>
        <el-form-item label="权限">
          <el-checkbox-group v-model="permissionForm.selectedPermIds">
            <el-row :gutter="12">
              <el-col
                v-for="p in permissionOptions"
                :key="p.id"
                :span="12"
                style="margin-bottom: 8px"
              >
                <el-checkbox :label="p.id" border style="width: 100%">
                  {{ p.permName }}（{{ p.permCode }}）
                </el-checkbox>
              </el-col>
            </el-row>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="permissionVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingPerms" @click="savePermissions">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getRoleList,
  createRole,
  updateRole,
  deleteRole,
  getRolePermissions,
  assignRolePermissions,
  getPermissionList
} from '@/api/user'

const loading = ref(false)
const list = ref([])

async function load() {
  loading.value = true
  try {
    const res = await getRoleList()
    list.value = res.data || []
  } catch (e) {
  } finally {
    loading.value = false
  }
}
onMounted(() => {
  loadPermissions()
  load()
})

// 新增/编辑
const editVisible = ref(false)
const editFormRef = ref()
const saving = ref(false)
const editForm = reactive({ id: null, roleCode: '', roleName: '', description: '' })
const editRules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

function openEdit(row) {
  editForm.id = row ? row.id : null
  editForm.roleCode = row ? row.roleCode : ''
  editForm.roleName = row ? row.roleName : ''
  editForm.description = row ? row.description || '' : ''
  editVisible.value = true
}

async function saveEdit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const payload = {
      roleName: editForm.roleName,
      description: editForm.description
    }
    if (editForm.id) {
      await updateRole(editForm.id, payload)
      ElMessage.success('保存成功')
    } else {
      await createRole({ ...payload, roleCode: editForm.roleCode })
      ElMessage.success('新增成功')
    }
    editVisible.value = false
    load()
  } catch (e) {
  } finally {
    saving.value = false
  }
}

// 删除
async function handleDelete(row) {
  await ElMessageBox.confirm(
    `确认删除角色「${row.roleName}」吗？角色下存在用户时无法删除。`,
    '提示',
    { type: 'warning' }
  )
  await deleteRole(row.id)
  ElMessage.success('删除成功')
  load()
}

// 分配权限
const permissionVisible = ref(false)
const permissionForm = reactive({ id: null, roleName: '', selectedPermIds: [] })
const permissionOptions = ref([])
const savingPerms = ref(false)

async function loadPermissions() {
  try {
    const res = await getPermissionList()
    permissionOptions.value = res.data || []
  } catch (e) {}
}

async function openPermission(row) {
  permissionForm.id = row.id
  permissionForm.roleName = row.roleName
  permissionForm.selectedPermIds = []
  permissionVisible.value = true
  try {
    const res = await getRolePermissions(row.id)
    permissionForm.selectedPermIds = (res.data && res.data.permissionIds) || []
  } catch (e) {}
}

async function savePermissions() {
  savingPerms.value = true
  try {
    await assignRolePermissions(permissionForm.id, permissionForm.selectedPermIds)
    ElMessage.success('权限分配成功')
    permissionVisible.value = false
  } catch (e) {
  } finally {
    savingPerms.value = false
  }
}
</script>

<style scoped>
.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>