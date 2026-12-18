import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import vm from 'node:vm'

const ref = value => ({ value })
const plain = value => JSON.parse(JSON.stringify(value))

function feature(path, name, overrides = {}) {
  const messages = [], calls = [], copies = []
  const context = {
    ref,
    ElMessage: Object.fromEntries(['error', 'warning', 'info', 'success'].map(kind => [kind, text => messages.push([kind, text])])),
    copyText: async text => copies.push(text),
    ...overrides,
  }
  const source = readFileSync(new URL(`../../frontend/src/${path}.js`, import.meta.url), 'utf8')
    .replace(/^import .+\n/gm, '').replace(/^export /gm, '')
  vm.createContext(context)
  vm.runInContext(`${source}\nglobalThis.create = ${name}`, context)
  return { create: context.create, messages, calls, copies }
}

test('未配置行调用配置接口并更新状态，已配置行读取已有链接', async () => {
  const requests = [], reloads = [], refreshes = []
  const { create, messages } = feature('features/registered/useTwoFactor', 'useTwoFactor', {
    configureTwoFactor: async payload => {
      requests.push(['post', plain(payload)])
      return { ok: true, results: { A: { ok: true, created: true, configured: true, email: 'A', secret: 'SECRET', link: 'https://2fa.jinzechen.fun/tok/SECRET', otpauth_uri: 'otpauth://x' } } }
    },
    getRegisteredTwoFactor: async email => {
      requests.push(['get', email])
      return { ok: true, configured: true, email, secret: 'OLD', link: 'https://2fa.jinzechen.fun/tok/OLD', otpauth_uri: 'otpauth://old' }
    },
  })
  const row = { email: 'A', has_2fa: 0 }
  const state = create({
    statsStore: { refresh: () => refreshes.push(1) }, confirm: async () => true,
    load: async flag => reloads.push(flag),
  })
  await state.open(row)
  assert.deepEqual(requests[0], ['post', { emails: ['A'], regenerate: false }])
  assert.equal(row.has_2fa, 1)
  assert.equal(state.data.value.link, 'https://2fa.jinzechen.fun/tok/SECRET')
  assert.equal(state.visible.value, true)
  assert.equal(refreshes.length, 1)
  assert.deepEqual(reloads, [false])
  assert.deepEqual(plain(messages), [['success', '已配置 2FA']])

  const configuredRow = { email: 'B', has_2fa: 1 }
  await state.open(configuredRow)
  assert.deepEqual(requests[1], ['get', 'B'])
  assert.equal(state.data.value.secret, 'OLD')
  assert.equal(requests.length, 2)
})

test('重新生成需要确认且取消时不发请求，复制使用当前链接', async () => {
  let allowed = false
  const requests = [], copies = []
  const { create } = feature('features/registered/useTwoFactor', 'useTwoFactor', {
    configureTwoFactor: async payload => {
      requests.push(plain(payload))
      return { ok: true, results: { A: { ok: true, created: true, configured: true, email: 'A', secret: 'NEW', link: 'https://2fa.jinzechen.fun/tok/NEW', otpauth_uri: 'otpauth://new' } } }
    },
    getRegisteredTwoFactor: async email => ({
      ok: true, configured: true, email, secret: 'OLD',
      link: 'https://2fa.jinzechen.fun/tok/OLD', otpauth_uri: 'otpauth://old',
    }),
  })
  const row = { email: 'A', has_2fa: 1 }
  const state = create({ confirm: async () => allowed, load: async () => {} })
  await state.open(row)
  await state.regenerate()
  assert.equal(requests.length, 0)
  allowed = true
  await state.open(row)
  await state.regenerate()
  assert.deepEqual(requests[0], { emails: ['A'], regenerate: true })
  assert.equal(state.data.value.secret, 'NEW')
})
