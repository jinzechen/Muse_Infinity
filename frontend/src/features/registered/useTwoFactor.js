import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { configureTwoFactor, getRegisteredTwoFactor } from '@/api/registered'
import { copyText } from '@/utils/clipboard'

export function useTwoFactor({ statsStore, confirm, load } = {}) {
  const visible = ref(false)
  const loading = ref(false)
  const busyEmail = ref('')
  const data = ref(null)
  const currentRow = ref(null)

  async function open(row, { regenerate = false } = {}) {
    if (!row?.email || loading.value) return
    if (regenerate && confirm) {
      const ok = await confirm(`重新生成 ${row.email} 的 2FA 密钥？旧链接将失效。`)
      if (!ok) return
    }
    loading.value = true
    busyEmail.value = row.email
    try {
      let result
      if (row.has_2fa && !regenerate) {
        result = await getRegisteredTwoFactor(row.email)
      } else {
        result = await configureTwoFactor({ emails: [row.email], regenerate })
      }
      if (result?.ok === false) {
        ElMessage.error(result.message || result.label || '配置 2FA 失败')
        return
      }
      const payload = result.results ? result.results[row.email] : result
      if (!payload?.ok) {
        ElMessage.error(payload?.label || '配置 2FA 失败')
        return
      }
      data.value = payload
      currentRow.value = row
      visible.value = true
      if (payload.configured) {
        row.has_2fa = 1
        if (payload.created) {
          ElMessage.success(regenerate ? '已重新生成 2FA 密钥' : '已配置 2FA')
          if (statsStore?.refresh) statsStore.refresh()
          if (load) await load(false)
        }
      }
    } catch (error) {
      ElMessage.error(error.message || '配置 2FA 失败')
    } finally {
      loading.value = false
      busyEmail.value = ''
    }
  }

  async function copy(field = 'link') {
    const value = data.value?.[field] || ''
    if (!value) {
      ElMessage.warning('暂无可复制内容')
      return
    }
    try {
      await copyText(value)
      ElMessage.success(field === 'link' ? '已复制 2FA 链接' : field === 'secret' ? '已复制 TOTP 密钥' : '已复制')
    } catch (error) {
      ElMessage.error('复制失败: ' + (error.message || '未知错误'))
    }
  }

  function regenerate() {
    if (currentRow.value) return open(currentRow.value, { regenerate: true })
  }

  return { visible, loading, busyEmail, data, open, copy, regenerate }
}
