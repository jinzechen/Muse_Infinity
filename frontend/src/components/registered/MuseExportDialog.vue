<script setup>
import { ref, watch } from 'vue'

const visible = defineModel('visible', { type: Boolean, default: false })
const props = defineProps({ count: { type: Number, default: 0 }, loading: { type: Boolean, default: false } })
const emit = defineEmits(['submit'])
const password = ref('')
const confirm = ref('')
const proxy = ref('')
const error = ref('')

watch(visible, (open) => { if (open) { password.value = ''; confirm.value = ''; error.value = '' } })

function submit() {
  if (new TextEncoder().encode(password.value).length < 8) { error.value = '密码至少 8 个字节'; return }
  if (password.value !== confirm.value) { error.value = '两次密码不一致'; return }
  error.value = ''
  emit('submit', { password: password.value, proxy: proxy.value })
}
</script>

<template>
  <el-dialog v-model="visible" title="导出 Muse 安卓加密账号包" width="520px" top="12vh">
    <p class="hint">
      导出为 <code>Kongbai333/muse-android</code> 的 <code>.muse-account</code> 协议（PBKDF2-HMAC-SHA256 600000 次 + AES-256-GCM）。
      将导出 {{ count ? `选中的 ${count} 个账号` : '全部账号' }}，密码只用于本次加密，请妥善保管。
    </p>
    <el-form label-position="top">
      <el-form-item label="迁移密码（至少 8 个字节）">
        <el-input v-model="password" type="password" show-password autocomplete="new-password" />
      </el-form-item>
      <el-form-item label="确认密码">
        <el-input v-model="confirm" type="password" show-password autocomplete="new-password" />
      </el-form-item>
      <el-form-item label="附带静态代理（可选，写入账号包并绑定到导出的账号）">
        <el-input v-model="proxy" placeholder="例如 socks5://user:pass@host:1080 或 host:port:user:pass" clearable />
      </el-form-item>
    </el-form>
    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon />
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="loading" @click="submit">生成加密账号包</el-button>
    </template>
  </el-dialog>
</template>
