<template>
  <div class="equipment-detail">
    <el-page-header @back="$router.back()" content="设备详情" style="margin-bottom: 16px" />

    <el-card shadow="never" v-loading="loading">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="设备名称">{{ detail.name }}</el-descriptions-item>
          <el-descriptions-item label="设备编号">{{ detail.equipmentNo }}</el-descriptions-item>
          <el-descriptions-item label="型号">{{ detail.model }}</el-descriptions-item>
          <el-descriptions-item label="品牌">{{ detail.brand }}</el-descriptions-item>
          <el-descriptions-item label="序列号">{{ detail.serialNo || '-' }}</el-descriptions-item>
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
          <el-descriptions-item label="备注" :span="2">
            <span style="white-space: pre-wrap">{{ detail.remark || '-' }}</span>
          </el-descriptions-item>
        </el-descriptions>
        <div class="detail-footer">
          <el-button
            v-if="canBorrow(detail)"
            type="primary"
            size="large"
            @click="$router.push({ path: '/portal/equipment', query: { applyId: detail.id } })"
          >
            去申请借用
          </el-button>
          <el-button
            v-if="canUrgent(detail)"
            type="warning"
            size="large"
            @click="$router.push({ path: '/portal/equipment', query: { urgentId: detail.id } })"
          >
            急用申请
          </el-button>
        </div>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getEquipmentDetail } from '@/api/equipment'
import { EQUIPMENT_STATUS, statusLabel, statusType } from '@/constants/status'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const detail = ref(null)

onMounted(async () => {
  try {
    const res = await getEquipmentDetail(route.params.id)
    detail.value = res.data
  } catch (e) {
    ElMessage.error('设备详情加载失败')
    router.back()
  } finally {
    loading.value = false
  }
})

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
</script>

<style scoped>
.detail-footer {
  margin-top: 24px;
  text-align: right;
}
</style>