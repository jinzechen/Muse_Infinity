<script setup>
const visible = defineModel('visible', { type: Boolean, default: false })
defineProps({ data: { type: Object, default: null } })
const emit = defineEmits(['regenerate', 'copy'])
</script>

<template>
  <el-dialog v-model="visible" :title="`2FA · ${data?.email || ''}`" width="680px" top="10vh">
    <template v-if="data">
      <el-alert type="success" :closable="false" show-icon style="margin-bottom: 14px"
        title="已生成 2FA 链接。验证码由你部署的 Cloudflare TOTP Worker 实时生成。" />
      <div style="margin-bottom: 14px">
        <div class="lbl">2FA 验证码链接</div>
        <div style="display: flex; gap: 8px">
          <el-input :model-value="data.link" readonly class="mono" />
          <el-button type="primary" @click="emit('copy', 'link')">复制链接</el-button>
        </div>
        <div class="hint" style="margin-top: 6px">
          打开后显示当前 6 位验证码；链接含密钥，请只发给账号本人。
          <el-link v-if="data.link" :href="data.link" target="_blank" rel="noopener noreferrer" type="primary" style="margin-left: 6px">
            打开验证码页
          </el-link>
        </div>
      </div>
      <div style="margin-bottom: 14px">
        <div class="lbl">TOTP 密钥（Base32）</div>
        <div style="display: flex; gap: 8px">
          <el-input :model-value="data.secret" readonly class="mono" />
          <el-button @click="emit('copy', 'secret')">复制密钥</el-button>
        </div>
      </div>
      <div style="margin-bottom: 6px">
        <div class="lbl">otpauth 链接（可导入验证器 App）</div>
        <div style="display: flex; gap: 8px">
          <el-input :model-value="data.otpauth_uri" readonly class="mono" />
          <el-button @click="emit('copy', 'otpauth_uri')">复制</el-button>
        </div>
      </div>
    </template>
    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
      <el-button type="warning" plain @click="emit('regenerate')">重新生成密钥</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.lbl { font-size: 12px; color: var(--el-text-color-secondary); margin-bottom: 4px; }
</style>
