<template>
  <div class="configs-view">
    <el-card shadow="never" style="max-width: 640px">
      <template #header>
        <div class="card-header-row">
          <span>系统参数配置</span>
          <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        </div>
      </template>
      <el-alert
        type="info"
        :closable="false"
        title="配置保存后立即生效，请谨慎修改。逾期扫描/临期检测每日执行（定时任务），逾期提醒每日 09:00 推送。"
        style="margin-bottom: 20px"
      />
      <el-form label-width="150px">
        <el-form-item label="临期提醒天数（天）">
          <el-input-number v-model="form.remindDays" :min="0" :max="30" style="width: 200px" />
          <div class="form-tip">距离应还日期达到该天数时生成临期提醒。</div>
        </el-form-item>
        <el-form-item label="单次借用天数上限（天）">
          <el-input-number v-model="form.maxBorrowDays" :min="1" :max="365" style="width: 200px" />
          <div class="form-tip">超出该时限的借用申请将被拒绝。</div>
        </el-form-item>
        <el-form-item label="同时借用数量上限">
          <el-input-number v-model="form.maxBorrowCount" :min="1" :max="100" style="width: 200px" />
          <div class="form-tip">单用户在借与待审批申请合计上限。</div>
        </el-form-item>
        <el-form-item label="逾期每日违约金（元）">
          <el-input-number v-model="form.overdueDailyFee" :min="0" :precision="2" :step="0.5" style="width: 200px" />
          <div class="form-tip">逾期期间每日产生的费用标准。</div>
        </el-form-item>
        <el-form-item label="默认注册角色">
          <el-input v-model="form.defaultRole" placeholder="如 STUDENT" style="width: 200px" />
          <div class="form-tip">新注册用户默认分配的角色编码。</div>
        </el-form-item>
        <el-form-item label="邮件通知开关">
          <el-switch
            v-model="form.mailEnabled"
            active-text="开启"
            inactive-text="关闭"
            :active-value="true"
            :inactive-value="false"
          />
        </el-form-item>
        <el-form-item label="逾期检查时间">
          <el-time-picker
            v-model="form.overdueCheckTime"
            value-format="HH:mm"
            format="HH:mm"
            placeholder="每日检查时间"
            style="width: 140px"
          />
          <div class="form-tip">每日定时执行逾期扫描与临期检测的时间。</div>
        </el-form-item>

        <el-divider content-position="left">AI 智能审批建议</el-divider>
        <el-form-item label="AI 审批建议开关">
          <el-switch
            v-model="form.aiEnabled"
            active-text="开启"
            inactive-text="关闭"
            :active-value="true"
            :inactive-value="false"
          />
          <div class="form-tip">开启后，审批时可生成智能审批建议辅助决策。</div>
        </el-form-item>
        <el-form-item label="AI 接口地址">
          <el-input v-model="form.aiBaseUrl" placeholder="https://api.deepseek.com/v1" style="width: 320px" />
          <div class="form-tip">AI 服务接口地址（OpenAI 兼容），留空使用默认值。</div>
        </el-form-item>
        <el-form-item label="AI 模型名称">
          <el-input v-model="form.aiModel" placeholder="deepseek-chat" style="width: 220px" />
          <div class="form-tip">AI 模型名称，留空使用默认值。</div>
        </el-form-item>
        <el-form-item label="AI 接口密钥">
          <el-input
            v-model="form.aiApiKey"
            type="password"
            show-password
            placeholder="未修改则留空"
            style="width: 320px"
          />
          <div class="form-tip">密钥仅保存于服务端参数表，前端不回显明文；留空表示不修改已有密钥。</div>
        </el-form-item>

        <el-divider content-position="left">AI 自动审批（急用申请）</el-divider>
        <el-form-item label="AI 自动审批开关">
          <el-switch
            v-model="form.aiAutoApproveEnabled"
            active-text="开启"
            inactive-text="关闭"
            :active-value="true"
            :inactive-value="false"
          />
          <div class="form-tip">开启后，待审批申请在距借用开始时间达到下方分钟数前仍未审批时，由 AI 评估并自动审批，全程留痕。</div>
        </el-form-item>
        <el-form-item label="自动审批提前分钟">
          <el-input-number v-model="form.aiAutoApproveMinutes" :min="1" :max="120" style="width: 200px" />
          <div class="form-tip">距借用开始时间该分钟数内仍未审批的申请触发 AI 自动审批。</div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getConfigs, updateConfigs } from '@/api/system'

const saving = ref(false)
const form = reactive({
  remindDays: 1,
  maxBorrowDays: 30,
  maxBorrowCount: 5,
  overdueDailyFee: 0,
  defaultRole: '',
  mailEnabled: false,
  overdueCheckTime: '00:10',
  aiEnabled: false,
  aiBaseUrl: 'https://api.deepseek.com/v1',
  aiModel: 'deepseek-chat',
  aiApiKey: '',
  aiAutoApproveEnabled: false,
  aiAutoApproveMinutes: 30
})

const STRING_KEYS = ['defaultRole', 'overdueCheckTime', 'aiBaseUrl', 'aiModel', 'aiApiKey']
const BOOLEAN_KEYS = ['mailEnabled', 'aiEnabled', 'aiAutoApproveEnabled']

async function load() {
  try {
    const res = await getConfigs()
    const data = res.data || {}
    Object.keys(form).forEach((key) => {
      if (data[key] !== undefined && data[key] !== null) {
        if (key === 'aiApiKey' && data[key] === '****') {
          form[key] = ''
        } else if (BOOLEAN_KEYS.includes(key)) {
          form[key] = data[key] === true || data[key] === 'true' || data[key] === 1 || data[key] === '1'
        } else if (STRING_KEYS.includes(key)) {
          form[key] = String(data[key])
        } else {
          form[key] = data[key]
        }
      }
    })
  } catch (e) {}
}
onMounted(load)

async function save() {
  saving.value = true
  try {
    const configs = {}
    Object.keys(form).forEach((key) => {
      let value = form[key]
      if (typeof value === 'boolean') {
        value = value ? 'true' : 'false'
      }
      configs[key] = String(value)
    })
    await updateConfigs(configs)
    ElMessage.success('保存成功')
  } catch (e) {
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.card-header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.form-tip {
  font-size: 12px;
  color: #777f7b;
  margin-top: 4px;
  width: 260px;
}
</style>