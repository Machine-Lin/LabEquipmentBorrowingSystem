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

        <el-divider content-position="left">信用分规则</el-divider>
        <el-form-item label="信用分基础分">
          <el-input-number v-model="form.creditFullScore" :min="1" :max="1000" style="width: 200px" />
          <div class="form-tip">新用户初始信用分，也是计算当前信用分的满分基准。</div>
        </el-form-item>
        <el-form-item label="每次逾期扣分">
          <el-input-number v-model="form.creditDeductPerOverdue" :min="1" :max="100" style="width: 200px" />
          <div class="form-tip">信用分 = 基础分 - 历史逾期次数 × 每次逾期扣分（下限 0）。</div>
        </el-form-item>
        <el-form-item label="归还声明与验核不符扣分">
          <el-input-number v-model="form.creditDeductMismatch" :min="1" :max="100" style="width: 200px" />
          <div class="form-tip">用户归还声明（是否破损）与管理员验核结果不符时，单次扣减的信用分。</div>
        </el-form-item>
        <el-form-item label="设备损坏责任扣分">
          <el-input-number v-model="form.creditDeductDamage" :min="1" :max="100" style="width: 200px" />
          <div class="form-tip">借用期间设备验核为损坏时，单次扣减的信用分（无论归还声明是否诚实）。</div>
        </el-form-item>
        <el-form-item label="设备丢失责任扣分">
          <el-input-number v-model="form.creditDeductLost" :min="1" :max="100" style="width: 200px" />
          <div class="form-tip">借用期间设备验核为丢失时，单次扣减的信用分（无论归还声明是否诚实）。</div>
        </el-form-item>

        <el-divider content-position="left">AI 急用归还核验</el-divider>
        <el-form-item label="急用核验最低信用分">
          <el-input-number v-model="form.urgentVerifyMinCredit" :min="0" :max="1000" style="width: 200px" />
          <div class="form-tip">设备全部归还待核验时发起急用申请，申请人信用分低于该值时 AI 核验不予放行。</div>
        </el-form-item>
        <el-form-item label="急用归还人最低信用分">
          <el-input-number v-model="form.urgentVerifyReturnerMinCredit" :min="0" :max="1000" style="width: 200px" />
          <div class="form-tip">急用核验时，仅允许从「归还声明完好且原归还人信用分不低于该值」的归还待核验记录中挑选一台释放。</div>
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
  aiAutoApproveMinutes: 30,
  creditFullScore: 100,
  creditDeductPerOverdue: 10,
  creditDeductMismatch: 10,
  creditDeductDamage: 20,
  creditDeductLost: 50,
  urgentVerifyMinCredit: 80,
  urgentVerifyReturnerMinCredit: 80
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