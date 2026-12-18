<template>
  <div class="profile-view">
    <el-row :gutter="16">
      <el-col :span="10">
        <el-card shadow="never">
          <template #header><span>基本信息</span></template>
          <el-form ref="profileFormRef" :model="profileForm" :rules="profileRules" label-width="90px">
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
import { ref, reactive, onMounted } from 'vue'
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

async function loadMe() {
  const res = await me()
  const d = res.data
  profileForm.loginNo = d.loginNo
  profileForm.realName = d.realName
  profileForm.phone = d.phone || ''
  profileForm.email = d.email || ''
  profileForm.createTime = d.createTime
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