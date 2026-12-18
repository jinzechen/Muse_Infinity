<script setup>
import { computed, onActivated, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getTwoFactorConfig, saveTwoFactorConfig, testTwoFactor } from '@/api/settings'
import AppIcon from '@/components/AppIcon.vue'
import FooterToolbar from '@/components/FooterToolbar.vue'
import { useRouter } from 'vue-router'

const router = useRouter()

const baseUrl = ref('https://2fa.jinzechen.fun')
const autoConfigure = ref(false)
const saved = ref({ base_url: '', auto_configure: false })
const linkTemplate = ref('')
const defaultBaseUrl = ref('https://2fa.jinzechen.fun')
const loading = ref(true)
const saving = ref(false)
const testing = ref(false)

const preview = computed(() => {
  const base = (baseUrl.value || '').trim().replace(/\/+$/, '')
  return base ? `${base}/tok/<BASE32_SECRET>` : '/tok/<BASE32_SECRET>'
})

async function load() {
  loading.value = true
  try {
    const res = await getTwoFactorConfig()
    const cfg = res.config || {}
    saved.value = cfg
    baseUrl.value = cfg.base_url || res.default_base_url || ''
    autoConfigure.value = !!cfg.auto_configure
    defaultBaseUrl.value = res.default_base_url || baseUrl.value
    linkTemplate.value = res.link_template || preview.value
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function save() {
  const url = (baseUrl.value || '').trim()
  if (!url) {
    ElMessage.warning('请填写 Cloudflare TOTP Worker 地址')
    return
  }
  if (autoConfigure.value && !/^https?:\/\/[^\s/]+/i.test(url)) {
    ElMessage.warning('TOTP Worker 地址需为 http(s):// 开头的完整 URL')
    return
  }
  saving.value = true
  try {
    const res = await saveTwoFactorConfig({ base_url: url, auto_configure: autoConfigure.value })
    saved.value = res.config || {}
    baseUrl.value = saved.value.base_url || url
    autoConfigure.value = !!saved.value.auto_configure
    linkTemplate.value = res.link_template || preview.value
    ElMessage.success('2FA 配置已保存')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function test() {
  testing.value = true
  try {
    const res = await testTwoFactor()
    ElMessage.success(res.message || '连接正常')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    testing.value = false
  }
}

onActivated(() => load())
load()
</script>

<template>
  <div class="page" v-loading="loading">
    <header class="page-heading">
      <div>
        <p class="page-eyebrow">账号安全</p>
        <h1>2FA 配置</h1>
        <p class="page-subtitle">配置你部署在 Cloudflare 上的 TOTP Worker，并决定新注册账号是否自动生成 2FA 链接。</p>
      </div>
      <el-button @click="router.push({ path: '/registered' })">查看注册结果</el-button>
    </header>

    <el-card shadow="never" style="max-width: 760px">
      <template #header>
        <span class="section-title" style="margin: 0">2FA（TOTP）配置</span>
      </template>

      <el-alert
        type="info" :closable="false" show-icon style="margin-bottom: 16px"
        title="验证码由你自己的 Cloudflare TOTP Worker 生成，本工具只负责生成密钥和拼接链接，不在本地计算 2FA。"
      ><template #icon><AppIcon name="InfoFilled" /></template></el-alert>

      <el-form label-position="top">
        <el-form-item label="Cloudflare TOTP Worker 地址">
          <el-input
            v-model="baseUrl"
            placeholder="https://2fa.jinzechen.fun"
            clearable
          />
          <div class="hint" style="margin-top: 4px">
            例如 <code>https://2fa.jinzechen.fun</code>（你已在 CF 搭建好的 Worker）。生成格式：<code>{{ preview }}</code>
          </div>
        </el-form-item>

        <el-form-item>
          <div style="display: flex; align-items: center; gap: 12px; flex-wrap: wrap">
            <el-switch v-model="autoConfigure" />
            <div>
              <div style="font-weight: 600">自动配置 2FA</div>
              <div class="hint">开启后，新注册成功的账号会自动生成并保存 TOTP 密钥，注册结果标记为「已配置 2FA」。</div>
            </div>
          </div>
        </el-form-item>

        <el-alert
          type="warning" :closable="false" show-icon
          title="muse 暂未开放绑定 TOTP 的公开接口：这里的配置 2FA 是在本工具生成并保存密钥与 CF Worker 验证码链接，不会修改 muse 服务端账号设置。链接含密钥，请妥善保管。"
        ><template #icon><AppIcon name="Warning" /></template></el-alert>
      </el-form>
    </el-card>

    <FooterToolbar>
      <template #left>
        当前链接格式：{{ linkTemplate || preview }}
      </template>
      <el-button :loading="testing" @click="test">测试 Worker</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
    </FooterToolbar>
  </div>
</template>
