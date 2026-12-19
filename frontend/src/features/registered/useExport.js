import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { bulkDeleteAccounts } from '@/api/accounts'
import { bulkDeleteRegistered, exportMuseAndroid, exportRegistered, listExportFormats } from '@/api/registered'
import { b64ToBytes, saveBlob } from '@/utils/download'

export function useExport({ selected, confirm, statsStore, runtime, load }) {
  const formats = ref([])
  const exporting = ref(false)
  const visible = ref(false)
  const text = ref('')
  const count = ref(0)
  const filename = ref('')
  const label = ref('')
  const emails = ref([])
  const deleting = ref(false)
  const mime = ref('text/plain;charset=utf-8')
  const museVisible = ref(false)
  const museFormat = ref(null)
  const museSaving = ref(false)
  const buttonText = computed(() => selected.value.length ? `导出选中 (${selected.value.length})` : '导出全部')

  async function loadFormats() {
    if (formats.value.length) return
    try {
      const result = await listExportFormats()
      formats.value = result.formats || []
    } catch (error) { ElMessage.error('加载导出格式失败: ' + error.message) }
  }

  async function doRun(format) {
    const selectedEmails = selected.value.map(row => row.email)
    const payload = selectedEmails.length
      ? { format: format.id, emails: selectedEmails }
      : { format: format.id, all: true }
    exporting.value = true
    try {
      const result = await exportRegistered(payload)
      emails.value = (result.emails || []).filter(Boolean)
      if (result.mode === 'download') {
        saveBlob(b64ToBytes(result.b64), result.filename, result.mime)
        ElMessage.success(`已下载 ${result.filename}（${result.count} 个账号）`)
        return
      }
      text.value = result.text || ''
      mime.value = 'text/plain;charset=utf-8'
      count.value = result.count || 0
      filename.value = result.filename || 'export.txt'
      label.value = result.label || format.label
      visible.value = true
    } catch (error) { ElMessage.error('导出失败: ' + error.message) }
    finally { exporting.value = false }
  }

  function run(format) {
    if (format?.id === 'muse_android_encrypted') {
      museFormat.value = format
      museVisible.value = true
      return Promise.resolve()
    }
    return doRun(format)
  }

  async function submitMuseExport({ password, proxy = '' } = {}) {
    const pwd = String(password || '')
    if (new TextEncoder().encode(pwd).length < 8) {
      ElMessage.warning('迁移密码至少 8 个字节（建议 8 位以上）')
      return
    }
    const selectedEmails = selected.value.map(row => row.email)
    const payload = { password: pwd, proxy: String(proxy || '').trim() }
    if (selectedEmails.length) payload.emails = selectedEmails
    else payload.all = true
    museSaving.value = true
    try {
      const result = await exportMuseAndroid(payload)
      text.value = result.content || ''
      mime.value = 'application/octet-stream'
      count.value = result.count || 0
      filename.value = result.filename || 'Muse-Accounts.muse-account'
      label.value = museFormat.value?.label || 'Muse 安卓加密账号包'
      emails.value = (result.emails || []).filter(Boolean)
      museVisible.value = false
      visible.value = true
      const skipped = result.skipped || []
      if (skipped.length) ElMessage.warning(`已生成，但跳过 ${skipped.length} 个没有 hatch_sess 的账号`)
      else ElMessage.success(`已生成加密账号包（${result.count} 个账号）`)
    } catch (error) { ElMessage.error('导出失败: ' + error.message) }
    finally { museSaving.value = false }
  }

  function download() { saveBlob(text.value, filename.value, mime.value) }

  async function downloadAndDelete() {
    download()
    const exportedEmails = emails.value
    if (!exportedEmails.length) return
    const confirmed = await confirm(
      `已下载 ${filename.value}。\n\n确定同时从「注册结果」与「邮箱列表」删除这 ${exportedEmails.length} 个账号吗？（不可恢复）`,
    )
    if (!confirmed) return
    deleting.value = true
    try {
      const result = await bulkDeleteRegistered({ emails: exportedEmails })
      let poolDeleted = 0
      try {
        const poolResult = await bulkDeleteAccounts({ emails: exportedEmails })
        poolDeleted = poolResult.deleted || 0
      } catch (_) {}
      ElMessage.success(`已删除：注册结果 ${result.deleted} 条 / 邮箱列表 ${poolDeleted} 条`)
      visible.value = false
      emails.value = []
      selected.value = []
      statsStore.refresh()
      load(true)
      runtime.bumpData()
    } catch (error) { ElMessage.error('删除失败: ' + error.message) }
    finally { deleting.value = false }
  }

  return { formats, exporting, visible, text, count, filename, label, emails, deleting, mime,
    buttonText, loadFormats, run, download, downloadAndDelete,
    museVisible, museFormat, museSaving, submitMuseExport }
}
