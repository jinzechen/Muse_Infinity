<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { importMuseAndroid } from '@/api/registered'

const visible = defineModel('visible', { type: Boolean, default: false })
const emit = defineEmits(['imported'])
const format = ref('bundle')
const text = ref('')
const password = ref('')
const name = ref('')
const email = ref('')
const proxy = ref('')
const loading = ref(false)
const result = ref(null)
const fileLabel = ref('')

watch(visible, (open) => {
  if (open) { format.value = 'bundle'; text.value = ''; password.value = ''; name.value = ''; email.value = ''; proxy.value = ''; result.value = null; fileLabel.value = '' }
})

async function onFile(event) {
  const file = event.target.files?.[0]
  if (!file) return
  if (file.size > 6 * 1024 * 1024) { ElMessage.error('文件超过 6MB 上限'); return }
  text.value = await file.text()
  fileLabel.value = file.name
  event.target.value = ''
}

async function submit() {
  if (!text.value.trim()) { ElMessage.warning('请选择 .muse-account 文件或粘贴账号包/Cookie 文本'); return }
  loading.value = true
  try {
    const res = await importMuseAndroid({
      format: format.value, text: text.value, password: password.value,
      name: name.value.trim(), email: email.value.trim(), proxy: proxy.value.trim(),
    })
    result.value = res
    ElMessage.success(`已导入 ${res.count || 0} 个账号`)
    emit('imported', res)
  } catch (e) { ElMessage.error('导入失败: ' + e.message) }
  finally { loading.value = false }
}
</script>

<template>
  <el-dialog v-model="visible" title="导入 Muse 安卓账号" width="640px" top="6vh">
    <el-alert
      type="info" :closable="false" show-icon style="margin-bottom: 12px"
      title="支持 Kongbai333/muse-android 的 .muse-account 加密账号包（PBKDF2-HMAC-SHA256 + AES-256-GCM）与单账号 Cookie 请求头文本。"
    />
    <el-radio-group v-model="format" style="margin-bottom: 12px">
      <el-radio-button value="bundle">加密账号包 (.muse-account)</el-radio-button>
      <el-radio-button value="cookie">Cookie 文本</el-radio-button>
    </el-radio-group>
    <el-form label-position="top">
      <el-form-item v-if="format === 'bundle'" label="迁移密码（导出时设置的密码）">
        <el-input v-model="password" type="password" show-password autocomplete="off" />
      </el-form-item>
      <el-form-item v-if="format === 'cookie'" label="账号名称 / 邮箱（用于保存与匹配）">
        <el-input v-model="name" placeholder="账号名称（可留空）" style="margin-bottom: 8px" />
        <el-input v-model="email" placeholder="邮箱地址（作为无名称账号的邮箱；可留空自动匹配已有账号）" />
      </el-form-item>
      <el-form-item label="可选静态代理（Cookie 文本可绑定；账号包自带代理会被保留）">
        <el-input v-model="proxy" placeholder="例如 socks5://user:pass@host:1080 或 host:port:user:pass" clearable />
      </el-form-item>
      <el-form-item :label="format === 'bundle' ? '.muse-account 文件内容（可选择文件或直接粘贴）' : '单账号 Cookie 请求头（单行，例如 hatch_sess=...; hatch_vml=...）'">
        <div style="display: flex; gap: 8px; margin-bottom: 8px; align-items: center; flex-wrap: wrap">
          <el-button @click="$refs.fileInput?.click()">选择文件</el-button>
          <input ref="fileInput" type="file" accept=".muse-account,.txt,.json" style="display: none" @change="onFile" />
          <span v-if="fileLabel" class="hint">已读取：{{ fileLabel }}</span>
        </div>
        <el-input v-model="text" type="textarea" :rows="format === 'bundle' ? 7 : 4" class="mono"
          :placeholder="format === 'bundle' ? '粘贴 .muse-account 的 JSON 内容' : 'Cookie: hatch_sess=...' " />
      </el-form-item>
    </el-form>
    <div v-if="result">
      <el-divider content-position="left">导入结果</el-divider>
      <div v-for="row in result.imported || []" :key="row.email" class="hint" style="line-height: 1.8">
        ✅ {{ row.email }}<span v-if="row.proxy"> · 代理 {{ row.proxy }}</span> · {{ row.name }}
      </div>
      <div v-for="err in result.errors || []" :key="err.index + err.error" class="hint" style="color: var(--el-color-warning); line-height: 1.8">
        ⚠ 第 {{ err.index }} 个（{{ err.name || '未命名' }}）：{{ err.error }}
      </div>
      <div v-if="result.proxies?.length" class="hint" style="margin-top: 6px">
        账号包内代理：{{ result.proxies.join('、') }}（已同步到代理池）
      </div>
    </div>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
      <el-button type="primary" :loading="loading" @click="submit">导入到注册结果</el-button>
    </template>
  </el-dialog>
</template>
