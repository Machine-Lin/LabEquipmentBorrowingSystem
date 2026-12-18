<template>
  <div class="category-view">
    <el-card shadow="never">
      <template #header>
        <div class="card-header-row">
          <span>设备分类管理</span>
          <div>
            <el-button type="primary" @click="openEdit()">新增一级分类</el-button>
          </div>
        </div>
      </template>
      <el-table
        :data="tree"
        row-key="id"
        :tree-props="{ children: 'children' }"
        v-loading="loading"
        stripe
        expand
        default-expand-all
      >
        <el-table-column prop="categoryName" label="分类名称" min-width="220" />
        <el-table-column label="父级分类" width="160">
          <template #default="{ row }">
            {{ parentName(row.parentId) }}
          </template>
        </el-table-column>
        <el-table-column prop="sortNo" label="排序号" width="90" align="center" />
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button size="small" @click="openEdit(row)">编辑</el-button>
              <el-button size="small" type="success" class="child-btn" @click="openEdit(null, row.id)">添加子级</el-button>
              <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑分类' : (editForm.parentId ? '新增子分类' : '新增一级分类')" width="440px" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="90px">
        <el-form-item label="父级分类">
          <el-tree-select
            v-model="editForm.parentId"
            :data="tree"
            :props="{ label: 'categoryName', children: 'children' }"
            check-strictly
            clearable
            placeholder="无（一级分类）"
            style="width: 100%"
          />
          <el-input-number :model-value="editForm.parentId" v-show="false" />
        </el-form-item>
        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="editForm.categoryName" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="editForm.sortNo" :min="0" />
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
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getCategoryTree,
  createCategory,
  updateCategory,
  deleteCategory
} from '@/api/equipment'

const loading = ref(false)
const tree = ref([])
const allNodes = ref([])

async function load() {
  loading.value = true
  try {
    const res = await getCategoryTree()
    tree.value = res.data || []
    const nodes = []
    const walk = (items, parentId) => {
      items.forEach((n) => {
        nodes.push({ ...n, parentId })
        if (n.children && n.children.length) walk(n.children, n.id)
      })
    }
    walk(tree.value, 0)
    allNodes.value = nodes
  } catch (e) {
  } finally {
    loading.value = false
  }
}
onMounted(load)

function parentName(id) {
  if (!id) return '-'
  const node = allNodes.value.find((n) => n.id === id)
  return node ? node.categoryName : '-'
}

const editVisible = ref(false)
const editFormRef = ref()
const saving = ref(false)
const editForm = reactive({ id: null, parentId: undefined, categoryName: '', sortNo: 0 })
const editRules = {
  categoryName: [{ required: true, message: '请输入分类名称', trigger: 'blur' }]
}

function openEdit(row, parentId) {
  editForm.id = row ? row.id : null
  editForm.parentId = row ? row.parentId || undefined : parentId
  editForm.categoryName = row ? row.categoryName : ''
  editForm.sortNo = row ? row.sortNo || 0 : 0
  editVisible.value = true
}

async function saveEdit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const payload = {
      parentId: editForm.parentId || 0,
      categoryName: editForm.categoryName,
      sortNo: editForm.sortNo || 0
    }
    if (editForm.id) {
      await updateCategory(editForm.id, payload)
    } else {
      await createCategory(payload)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } catch (e) {
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(
    `确认删除分类「${row.categoryName}」吗？分类下有子级或有设备时无法删除。`,
    '提示',
    { type: 'warning' }
  )
  await deleteCategory(row.id)
  ElMessage.success('删除成功')
  load()
}
</script>

<style scoped>
.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

/* 操作列按钮：一行排列、不换行、等距对齐 */
.row-actions {
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  gap: 8px;
  white-space: nowrap;
}
</style>