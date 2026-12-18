<script setup>
import { computed, onActivated, onDeactivated, onUnmounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElMessage } from 'element-plus'
import { useConfirm } from '@/composables/useConfirm'
import { fmtTime } from '@/api/request'
import {
  listFailedEmails, startFailedRetry, getFailedRetryStatus, stopFailedRetry, deleteFailedEmails,
} from '@/api/failed'
import { useFormStore, proxyText } from '@/stores/form'
import { useProxyStore } from '@/stores/proxy'
import { useStatsStore } from '@/stores/stats'
import { useRuntimeStore } from '@/stores/runtime'
import ProxySelect from '@/components/ProxySelect.vue'

const { form } = storeToRefs(useFormStore())
const { list: proxyList } = storeToRefs(useProxyStore())
const statsStore = useStatsStore()
const { dataVersion } = storeToRefs(useRuntimeStore())
const confirm = useConfirm()

const rows = ref([])
const summary = ref({ total: 0, by_category: {} })
const loading = ref(false)
const search = ref('')
const selected = ref([])
const retry = ref({ state: 'idle', counts: {}, jobs: [], total: 0 })

const intervalSeconds = ref(8)
const maxAttempts = ref(0)
const concurrency = ref(2)
const redeemMode = ref('pool')

const running = computed(() => retry.value.state === 'running')
const allChecked = computed(() => rows.value.length > 0 && rows.value.every((r) => selected.value.includes(r.email)))
const CAT_LABEL = {
  server_rejected: '服务端拒绝',
  pre_send_network: '发码前网络异常',
  protocol_error: '协议异常',
  otp_timeout: '收码超时',
  failed: '失败',
  unknown: '未知',
}
const STATUS_LABEL = {
  queued: '排队中', running: '执行中', retrying: '等待重试', success: '已成功', failed: '已停止', stopped: '已停止',
}
const STATUS_TYPE = {
  queued: 'info', running: 'primary', retrying: 'warning', success: 'success', failed: 'danger', stopped: 'info',
}

async function load() {
  loading.value = true
  try {
    const res = await listFailedEmails({ limit: 200, offset: 0, search: search.value.trim() })
    rows.value = res.items || []
    summary.value = res.summary || { total: 0, by_category: {} }
    const valid = new Set(rows.value.map((r) => r.email))
    selected.value = selected.value.filter((email) => valid.has(email))
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

function toggle(email) {
  const idx = selected.value.indexOf(email)
  if (idx >= 0) selected.value.splice(idx, 1)
  else selected.value.push(email)
}

function toggleAll() {
  if (allChecked.value) {
    const page = new Set(rows.value.map((r) => r.email))
    selected.value = selected.value.filter((email) => !page.has(email))
  } else {
    selected.value = [...new Set([...selected.value, ...rows.value.map((r) => r.email)])]
  }
}

let pollTimer = null
function stopPolling() {
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null }
}

async function refreshStatus({ reloadOnFinish = true } = {}) {
  try {
    const wasRunning = running.value
    const res = await getFailedRetryStatus()
    retry.value = res
    if (res.state === 'running') {
      if (!pollTimer) pollTimer = setInterval(refreshStatus, 1500)
    } else {
      stopPolling()
      if (wasRunning && reloadOnFinish) {
        await load()
        statsStore.refresh()
        ElMessage.success('失败邮箱重试任务已结束')
      }
    }
  } catch (_) { stopPolling() }
}

async function startRetry() {
  if (!selected.value.length) { ElMessage.warning('请先勾选要重新执行的失败邮箱'); return }
  if (!(await confirm(`将对选中的 ${selected.value.length} 个失败邮箱反复重试，直到成功或手动停止。开始吗？`))) return
  try {
    const res = await startFailedRetry({
      emails: selected.value,
      interval_seconds: Number(intervalSeconds.value) || 0,
      max_attempts: Number(maxAttempts.value) || 0,
      concurrency: Number(concurrency.value) || 1,
      proxy: proxyText(form.value),
      otp_timeout: Number(form.value.otpTimeout) || 120,
      lang: form.value.lang || 'ja',
      impersonate: form.value.impersonate || 'chrome142',
      send_caa: !!form.value.sendCaa,
      send_falco: !!form.value.sendFalco,
      resolve_ip: !!form.value.resolveIp,
      redeem_mode: redeemMode.value,
      auto_pool_own_code: !!form.value.autoPoolOwnCode,
    })
    retry.value = res
    ElMessage.success('失败邮箱重试已启动，进度见右下角运行日志')
    if (!pollTimer) pollTimer = setInterval(refreshStatus, 1500)
  } catch (e) {
    ElMessage.error(e.message || '启动失败')
  }
}

async function deleteSelected() {
  if (!selected.value.length) { ElMessage.warning('请先勾选要删除的失败邮箱'); return }
  if (!(await confirm(`删除选中的 ${selected.value.length} 个失败邮箱记录？删除后将从失败列表消失。`))) return
  try {
    const res = await deleteFailedEmails({ emails: [...selected.value] })
    ElMessage.success(`已删除 ${res.deleted || 0} 条失败记录`)
    selected.value = []
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function deleteAll() {
  if (!(await confirm('清空全部失败邮箱记录？此操作不可恢复。'))) return
  try {
    const res = await deleteFailedEmails({ all: true })
    ElMessage.success(`已清空 ${res.deleted || 0} 条失败记录`)
    selected.value = []
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function stopRetry() {
  try {
    const res = await stopFailedRetry()
    retry.value = res
    ElMessage.success('已请求停止重试')
  } catch (e) { ElMessage.error(e.message) }
}

function shortError(text) {
  const value = String(text || '')
  return value.length > 160 ? value.slice(0, 160) + '…' : value
}

onActivated(() => {
  load()
  refreshStatus({ reloadOnFinish: false })
})
onDeactivated(() => stopPolling())
onUnmounted(() => stopPolling())
</script>

<template>
  <div class="page failed-page">
    <header class="page-heading">
      <div>
        <p class="page-eyebrow">失败邮箱</p>
        <h1>失败邮箱重试</h1>
        <p class="page-subtitle">勾选失败的邮箱，丢回去反复执行注册，直到成功或手动停止；实时过程见右下角「运行日志」。</p>
      </div>
      <el-button @click="load"><el-icon><Refresh /></el-icon>刷新</el-button>
    </header>

    <el-card shadow="never" style="margin-bottom: 14px">
      <div class="summary-row">
        <el-tag size="small" type="danger" effect="plain">失败邮箱 {{ summary.total }}</el-tag>
        <el-tag v-for="(count, cat) in summary.by_category" :key="cat" size="small" type="warning" effect="plain">
          {{ CAT_LABEL[cat] || cat }} {{ count }}
        </el-tag>
      </div>
      <div class="toolbar">
        <el-input v-model="search" placeholder="搜索邮箱" clearable style="flex: 1; min-width: 160px" @keyup.enter="load" />
        <el-button @click="load">搜索</el-button>
        <el-button @click="toggleAll">{{ allChecked ? '取消本页全选' : '全选本页' }}</el-button>
      </div>
    </el-card>

    <el-card shadow="never" style="margin-bottom: 14px">
      <template #header><span class="section-title" style="margin: 0">重试参数</span></template>
      <div class="settings-grid">
        <label class="field">
          <span>重试间隔(秒)</span>
          <el-input-number v-model="intervalSeconds" :min="0" :max="600" controls-position="right" />
        </label>
        <label class="field">
          <span>最大次数（0=直到成功）</span>
          <el-input-number v-model="maxAttempts" :min="0" :max="1000" controls-position="right" />
        </label>
        <label class="field">
          <span>并发数</span>
          <el-input-number v-model="concurrency" :min="1" :max="5" controls-position="right" />
        </label>
        <label class="field">
          <span>兑换策略</span>
          <el-select v-model="redeemMode">
            <el-option label="从邀请码池兑换" value="pool" />
            <el-option label="仅注册，不兑码" value="none" />
          </el-select>
        </label>
        <label class="field field-wide">
          <span>重试代理</span>
          <ProxySelect v-model="form.proxy" :options="proxyList" placeholder="留空直连，或选择/填写代理" style="width: 100%" />
        </label>
      </div>
      <div class="retry-actions">
        <el-button type="primary" :disabled="!selected.length || running" @click="startRetry">
          <el-icon><VideoPlay /></el-icon>批量重新执行 ({{ selected.length }})
        </el-button>
        <el-button type="danger" plain :disabled="!running" @click="stopRetry">停止重试</el-button>
        <el-button type="danger" plain :disabled="!selected.length || running" @click="deleteSelected">删除选中 ({{ selected.length }})</el-button>
        <el-button type="danger" plain :disabled="running" @click="deleteAll">清空失败记录</el-button>
        <span v-if="running" class="hint">正在重试：成功 {{ retry.counts?.success || 0 }} / 处理中 {{ (retry.counts?.running || 0) + (retry.counts?.retrying || 0) }} / 停止 {{ retry.counts?.stopped || 0 }}</span>
      </div>
    </el-card>

    <el-card shadow="never" style="margin-bottom: 14px" v-if="retry.jobs?.length">
      <template #header>
        <div class="card-head">
          <span class="section-title" style="margin: 0">重试进度（{{ retry.state === 'running' ? '运行中' : '已结束' }}）</span>
          <el-button size="small" text @click="retry.jobs = []">收起</el-button>
        </div>
      </template>
      <div class="job-list">
        <div v-for="job in retry.jobs" :key="job.email" class="job-row">
          <div class="job-main">
            <span class="mono job-email">{{ job.email }}</span>
            <el-tag size="small" :type="STATUS_TYPE[job.status] || 'info'" effect="plain">
              {{ STATUS_LABEL[job.status] || job.status }}
            </el-tag>
            <span class="hint">第 {{ job.attempts }} 次</span>
          </div>
          <div v-if="job.last_error" class="hint job-error">{{ shortError(job.last_error) }}</div>
        </div>
      </div>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span class="section-title" style="margin: 0">失败邮箱列表</span>
          <span class="hint">已选 {{ selected.length }} / {{ rows.length }}</span>
        </div>
      </template>
      <el-skeleton v-if="loading && !rows.length" :rows="5" animated />
      <div v-else class="failed-list" v-loading="loading">
        <div v-for="row in rows" :key="row.email" class="failed-item" :class="{ picked: selected.includes(row.email) }">
          <el-checkbox :model-value="selected.includes(row.email)" :aria-label="`选择 ${row.email}`" @change="toggle(row.email)" />
          <div class="failed-body">
            <div class="failed-top">
              <span class="mono failed-email">{{ row.email }}</span>
              <el-tag size="small" type="warning" effect="plain">{{ CAT_LABEL[row.error_category] || row.error_category || '失败' }}</el-tag>
            </div>
            <div class="failed-meta">
              <span>尝试 {{ row.attempts }} 次</span>
              <span v-if="row.stage">阶段 {{ row.stage }}</span>
              <span>{{ fmtTime(row.last_ts) }}</span>
            </div>
            <div class="failed-error">{{ shortError(row.error) }}</div>
          </div>
        </div>
        <el-empty v-if="!rows.length" description="没有待重试的失败邮箱" :image-size="64" />
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.summary-row { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 8px; }
.settings-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); gap: 12px; }
.field { display: flex; flex-direction: column; gap: 6px; font-size: 13px; color: var(--label-2); }
.field :deep(.el-input-number), .field :deep(.el-select) { width: 100%; }
.field-wide { grid-column: 1 / -1; }
.retry-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; margin-top: 14px; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.failed-list { display: flex; flex-direction: column; gap: 8px; }
.failed-item {
  display: flex; align-items: flex-start; gap: 10px;
  padding: 12px; border-radius: 12px; background: var(--bg-2);
  border: 1px solid transparent;
}
.failed-item.picked { border-color: var(--accent); background: var(--fill-2); }
.failed-body { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 5px; }
.failed-top { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.failed-email, .job-email { font-weight: 600; font-size: 14px; overflow-wrap: anywhere; }
.failed-meta { display: flex; flex-wrap: wrap; gap: 10px; color: var(--label-2); font-size: 12px; }
.failed-error { color: var(--label-2); font-size: 12px; line-height: 1.5; overflow-wrap: anywhere; }
.job-list { display: flex; flex-direction: column; gap: 8px; }
.job-row { padding: 10px 12px; border-radius: 10px; background: var(--bg-2); }
.job-main { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.job-error { margin-top: 4px; overflow-wrap: anywhere; }
</style>
