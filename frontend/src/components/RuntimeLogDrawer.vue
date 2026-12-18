<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { copyText } from '@/utils/clipboard'
import { ElMessage } from 'element-plus'
import { useLogStreamStore } from '@/stores/logStream'

const store = useLogStreamStore()
const { entries, connected, panelOpen, unread } = storeToRefs(store)
const boxRef = ref(null)
const level = ref('all')
const query = ref('')
const narrow = ref(window.matchMedia('(max-width: 899px)').matches)

const filtered = computed(() => entries.value.filter((e) => {
  if (level.value !== 'all') {
    if (level.value === 'error' && !['ERROR', 'CRITICAL'].includes(e.level)) return false
    if (level.value === 'warn' && e.level !== 'WARNING') return false
    if (level.value === 'info' && !['INFO', 'DEBUG'].includes(e.level)) return false
  }
  if (query.value && !`${e.source} ${e.message}`.toLowerCase().includes(query.value.toLowerCase())) return false
  return true
}))

const LEVEL_CLASS = { ERROR: 'err', CRITICAL: 'err', WARNING: 'warn', INFO: 'ok', DEBUG: 'evt' }

function fmtTime(ts) {
  try { return new Date(ts * 1000).toLocaleTimeString('zh-CN', { hour12: false }) } catch (_) { return '' }
}

async function scrollBottom() {
  await nextTick()
  const el = boxRef.value
  if (el) el.scrollTop = el.scrollHeight
}

function openPanel() {
  store.open()
  scrollBottom()
}

async function copyAll() {
  const text = filtered.value.map((e) => `[${fmtTime(e.ts)}] [${e.level}] ${e.source}: ${e.message}`).join('\n')
  if (!text) { ElMessage.warning('暂无日志可复制'); return }
  await copyText(text)
}

let media
function onMedia(e) { narrow.value = e.matches }
onMounted(() => {
  media = window.matchMedia('(max-width: 899px)')
  narrow.value = media.matches
  media.addEventListener('change', onMedia)
  store.connect()
})
onUnmounted(() => media?.removeEventListener('change', onMedia))

watch(() => filtered.value.length, () => {
  if (panelOpen.value) scrollBottom()
})
watch(panelOpen, (open) => { if (open) scrollBottom() })
</script>

<template>
  <div>
    <button class="log-fab" type="button" aria-label="打开运行日志" @click="openPanel">
      <span class="dot" :class="{ on: connected }" />
      <span>运行日志</span>
      <span v-if="unread" class="badge">{{ unread > 99 ? '99+' : unread }}</span>
    </button>

    <el-drawer
      v-model="panelOpen" :direction="narrow ? 'btt' : 'rtl'"
      :size="narrow ? '78%' : '480px'" :with-header="false"
      class="runtime-log-drawer" aria-label="运行日志"
    >
      <div class="log-drawer">
        <div class="head">
          <div>
            <strong>运行日志</strong>
            <span class="conn" :class="{ on: connected }">{{ connected ? '实时连接中' : '重连中…' }}</span>
          </div>
          <el-button text @click="store.close()">完成</el-button>
        </div>
        <div class="filters">
          <el-radio-group v-model="level" size="small">
            <el-radio-button value="all">全部</el-radio-button>
            <el-radio-button value="info">信息</el-radio-button>
            <el-radio-button value="warn">警告</el-radio-button>
            <el-radio-button value="error">错误</el-radio-button>
          </el-radio-group>
          <el-input v-model="query" size="small" placeholder="搜索日志" clearable style="flex:1; min-width: 120px" />
        </div>
        <div class="actions">
          <el-button size="small" @click="store.clear()">清空</el-button>
          <el-button size="small" @click="copyAll">复制全部</el-button>
          <el-button size="small" @click="scrollBottom">回到底部</el-button>
        </div>
        <div ref="boxRef" class="log-list" role="log" aria-live="polite">
          <div v-for="e in filtered" :key="e.id" class="row" :class="LEVEL_CLASS[e.level] || 'evt'">
            <span class="ts">{{ fmtTime(e.ts) }}</span>
            <span class="src">{{ e.source }}</span>
            <span class="msg">{{ e.message }}</span>
          </div>
          <div v-if="!filtered.length" class="empty">等待后端运行日志… 执行注册、测活、补兑或重试后会实时显示在这里。</div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.log-fab {
  position: fixed;
  right: 14px;
  bottom: calc(78px + env(safe-area-inset-bottom, 0px));
  z-index: 35;
  min-height: 44px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0 14px;
  border: 1px solid var(--glass-border);
  border-radius: 999px;
  background: var(--glass-bg);
  color: var(--label);
  font-size: 13px;
  font-weight: 600;
  backdrop-filter: saturate(180%) blur(20px);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.08);
}
@media (min-width: 900px) {
  .log-fab { bottom: 24px; right: 24px; }
}
.dot { width: 8px; height: 8px; border-radius: 50%; background: var(--gray); }
.dot.on { background: var(--green); }
.badge {
  min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px;
  background: var(--red); color: #fff; font-size: 11px; line-height: 18px; text-align: center;
}
.log-drawer { display: flex; flex-direction: column; gap: 10px; height: 100%; min-height: 0; }
.head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.head strong { font-size: 17px; }
.conn { margin-left: 8px; font-size: 12px; color: var(--label-2); }
.conn::before { content: '●'; margin-right: 4px; color: var(--gray); }
.conn.on::before { color: var(--green); }
.filters, .actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.log-list {
  flex: 1 1 auto; min-height: 0; overflow-y: auto;
  padding: 10px 12px;
  border-radius: 12px;
  background: #1c1c1e;
  color: #f2f2f7;
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1.55;
}
.row { display: flex; gap: 8px; padding: 2px 0; word-break: break-word; }
.ts { color: #8e8e93; flex: none; }
.src { color: #64d2ff; flex: none; max-width: 34%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.msg { white-space: pre-wrap; }
.row.err .msg { color: #ff6961; }
.row.warn .msg { color: #ffd60a; }
.row.ok .msg { color: #d1d1d6; }
.row.evt .msg { color: #bf5af2; }
.empty { color: #8e8e93; padding: 24px 0; text-align: center; }
:deep(.runtime-log-drawer .el-drawer__body) { padding: 16px; }
</style>
