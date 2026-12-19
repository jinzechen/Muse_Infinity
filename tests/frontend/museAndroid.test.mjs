import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import vm from 'node:vm'

const ref = value => ({ value })
const plain = value => JSON.parse(JSON.stringify(value))

function feature(overrides = {}) {
  const messages = [], calls = []
  const context = {
    ref,
    computed: getter => ({ get value() { return getter() } }),
    TextEncoder,
    ElMessage: Object.fromEntries(['error', 'warning', 'info', 'success'].map(k => [k, text => messages.push([k, text])])),
    saveBlob: (...args) => calls.push(['download', ...args]),
    b64ToBytes: value => Buffer.from(value, 'base64'),
    ...overrides,
  }
  const source = readFileSync(new URL('../../frontend/src/features/registered/useExport.js', import.meta.url), 'utf8')
    .replace(/^import .+\n/gm, '').replace(/^export /gm, '')
  vm.createContext(context)
  vm.runInContext(`${source}\nglobalThis.create = useExport`, context)
  return { create: context.create, messages, calls }
}

test('Muse 安卓格式走密码弹窗并调用加密导出接口', async () => {
  const requests = []
  const { create, messages } = feature({
    exportMuseAndroid: async payload => { requests.push(plain(payload)); return { content: '{"format":"muse-account-transfer"}', filename: 'Muse-Accounts.muse-account', count: 2, emails: ['A', 'B'], skipped: ['C'] } },
    exportRegistered: async () => { throw new Error('不应调用普通导出') },
    listExportFormats: async () => ({ formats: [] }),
  })
  const selected = ref([{ email: 'A' }, { email: 'B' }])
  const state = create({ selected, confirm: async () => true, statsStore: { refresh() {} }, runtime: {}, load: async () => {} })
  await state.run({ id: 'muse_android_encrypted', label: 'Muse 安卓加密账号包' })
  assert.equal(state.museVisible.value, true)
  assert.equal(requests.length, 0)
  await state.submitMuseExport({ password: '123', proxy: '' })
  assert.equal(requests.length, 0)
  assert.ok(messages.some(([kind]) => kind === 'warning'))
  await state.submitMuseExport({ password: 'SYNTHETIC-pass-2026', proxy: 'socks5://u:p@h:1080' })
  assert.deepEqual(requests[0], { password: 'SYNTHETIC-pass-2026', proxy: 'socks5://u:p@h:1080', emails: ['A', 'B'] })
  assert.equal(state.visible.value, true)
  assert.equal(state.filename.value, 'Muse-Accounts.muse-account')
  assert.equal(state.mime.value, 'application/octet-stream')
  assert.equal(state.museVisible.value, false)
  assert.ok(messages.some(([kind, text]) => kind === 'warning' && text.includes('跳过 1')))
})
