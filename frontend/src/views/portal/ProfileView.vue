<template>
  <div class="profile-view">
    <el-card shadow="never" class="credit-card" style="margin-bottom: 16px">
      <template #header><span>我的信用分</span></template>
      <el-row :gutter="24" align="middle">
        <el-col :span="6" style="text-align: center">
          <div class="credit-score-num" :style="{ color: creditLevelColor }">{{ creditDetail.creditScore }}</div>
          <div style="color: #909399; font-size: 13px">当前信用分</div>
          <el-progress
            :percentage="creditPercent"
            :stroke-width="10"
            :show-text="false"
            :color="creditLevelColor"
            style="margin-top: 12px"
          />
        </el-col>
        <el-col :span="18">
          <el-descriptions :column="4" border>
            <el-descriptions-item label="基础分">{{ creditDetail.fullScore }}</el-descriptions-item>
            <el-descriptions-item label="历史逾期次数">{{ creditDetail.overdueCount }} 次</el-descriptions-item>
            <el-descriptions-item label="逾期扣分">{{ creditDetail.overdueDeduct }} 分</el-descriptions-item>
            <el-descriptions-item label="失信扣分（声明不符）">{{ creditDetail.mismatchDeduct }} 分</el-descriptions-item>
            <el-descriptions-item label="设备损坏扣分">{{ creditDetail.damageDeduct }} 分</el-descriptions-item>
            <el-descriptions-item label="设备丢失扣分">{{ creditDetail.lostDeduct }} 分</el-descriptions-item>
            <el-descriptions-item label="累计扣分">{{ creditDetail.totalDeduct }} 分</el-descriptions-item>
          </el-descriptions>
        </el-col>
      </el-row>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="10" class="basic-info-col">
        <el-card shadow="never" class="basic-info-card">
          <template #header><span>基本信息</span></template>
          <el-form ref="profileFormRef" :model="profileForm" :rules="profileRules" label-width="90px" class="basic-info-form">
            <el-form-item label="账号">
              <el-input :model-value="profileForm.loginNo" disabled />
            </el-form-item>
            <el-form-item label="姓名" prop="realName">
              <el-input v-model="profileForm.realName" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="profileForm.phone" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="profileForm.email" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="profileSaving" @click="saveProfile">保存修改</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="14">
        <el-card shadow="never">
          <template #header><span>修改密码</span></template>
          <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
            <el-form-item label="原密码" prop="oldPassword">
              <el-input v-model="pwdForm.oldPassword" type="password" show-password />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="8-20位，需包含字母和数字" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="pwdForm.confirmPassword" type="password" show-password />
            </el-form-item>
            <el-form-item>
              <el-button type="danger" :loading="pwdSaving" @click="savePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card shadow="never" style="margin-top: 16px">
          <template #header><span>我的角色</span></template>
          <div v-for="r in userStore.roles" :key="r" style="margin-bottom: 8px">
            <el-tag>{{ r === 'ADMIN' ? '管理员' : r === 'USER' ? '普通用户' : r }}</el-tag>
          </div>
          <el-descriptions :column="1" border style="margin-top: 12px">
            <el-descriptions-item label="注册时间">{{ profileForm.createTime || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { me, updateProfile, updatePassword } from '@/api/auth'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const profileFormRef = ref()
const profileForm = reactive({
  loginNo: '',
  realName: '',
  phone: '',
  email: '',
  createTime: ''
})
const profileRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ pattern: /^1\d{10}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}
const profileSaving = ref(false)

// 信用分
const creditDetail = reactive({
  creditScore: 0,
  fullScore: 100,
  overdueCount: 0,
  deductPerOverdue: 10,
  overdueDeduct: 0,
  mismatchDeduct: 0,
  damageDeduct: 0,
  lostDeduct: 0,
  totalDeduct: 0
})
const creditPercent = computed(() => {
  const full = creditDetail.fullScore || 100
  return Math.max(0, Math.min(100, Math.round((creditDetail.creditScore / full) * 100)))
})
const creditLevelColor = computed(() => {
  const score = creditDetail.creditScore
  if (score >= 80) return '#67c23a'
  if (score >= 60) return '#e6a23c'
  return '#f56c6c'
})

async function loadMe() {
  const res = await me()
  const d = res.data
  profileForm.loginNo = d.loginNo
  profileForm.realName = d.realName
  profileForm.phone = d.phone || ''
  profileForm.email = d.email || ''
  profileForm.createTime = d.createTime
  const cd = d.creditDetail || {}
  creditDetail.creditScore = d.creditScore ?? cd.creditScore ?? 0
  creditDetail.fullScore = cd.fullScore ?? 100
  creditDetail.overdueCount = cd.overdueCount ?? 0
  creditDetail.deductPerOverdue = cd.deductPerOverdue ?? 10
  creditDetail.overdueDeduct = cd.overdueDeduct ?? 0
  creditDetail.mismatchDeduct = cd.mismatchDeduct ?? 0
  creditDetail.damageDeduct = cd.damageDeduct ?? 0
  creditDetail.lostDeduct = cd.lostDeduct ?? 0
  creditDetail.totalDeduct = cd.totalDeduct ?? 0
}

async function saveProfile() {
  await profileFormRef.value.validate()
  profileSaving.value = true
  try {
    await updateProfile({
      realName: profileForm.realName,
      phone: profileForm.phone,
      email: profileForm.email
    })
    await userStore.fetchMe()
    ElMessage.success('个人信息已更新')
  } catch (e) {
  } finally {
    profileSaving.value = false
  }
}

const pwdFormRef = ref()
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, max: 20, message: '密码长度 8-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    {
      validator: (rule, value, callback) => {
        if (!value) callback(new Error('请再次输入新密码'))
        else if (value !== pwdForm.newPassword) callback(new Error('两次输入不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}
const pwdSaving = ref(false)

async function savePassword() {
  await pwdFormRef.value.validate()
  pwdSaving.value = true
  try {
    await updatePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirmPassword = ''
  } catch (e) {
  } finally {
    pwdSaving.value = false
  }
}

onMounted(loadMe)
</script>

<style scoped>
.credit-score-num {
  font-size: 40px;
  font-weight: 700;
  line-height: 1.2;
}
.basic-info-col {
  display: flex;
}
.basic-info-card {
  width: 100%;
  display: flex;
  flex-direction: column;
}
.basic-info-card :deep(.el-card__body) {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}
.basic-info-form {
  width: 100%;
  max-width: 360px;
}
</style>