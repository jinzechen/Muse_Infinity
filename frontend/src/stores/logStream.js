import { defineStore } from 'pinia'
import { ref } from 'vue'
import { API_BASE } from '@/api/request'

const MAX_ENTRIES = 1000

export const useLogStreamStore = defineStore('logStream', () => {
  const entries = ref([])
  const connected = ref(false)
  const panelOpen = ref(false)
  const unread = ref(0)
  let source = null
  let retryTimer = null
  let wanted = false

  function append(entry) {
    entries.value.push(entry)
    if (entries.value.length > MAX_ENTRIES) {
      entries.value.splice(0, entries.value.length - MAX_ENTRIES)
    }
    if (!panelOpen.value) unread.value += 1
  }

  function open() {
    panelOpen.value = true
    unread.value = 0
  }

  function close() {
    panelOpen.value = false
  }

  function clear() {
    entries.value = []
    unread.value = 0
  }

  function scheduleReconnect() {
    if (!wanted || retryTimer) return
    retryTimer = setTimeout(() => {
      retryTimer = null
      connect()
    }, 3000)
  }

  function connect() {
    wanted = true
    if (source) return
    try {
      source = new EventSource(`${API_BASE}/api/logs/stream?limit=200`)
      source.addEventListener('open', () => { connected.value = true })
      source.addEventListener('snapshot', (event) => {
        try {
          const items = JSON.parse(event.data || '[]')
          entries.value = Array.isArray(items) ? items.slice(-MAX_ENTRIES) : []
        } catch (_) { /* 忽略损坏快照 */ }
        connected.value = true
      })
      source.addEventListener('log', (event) => {
        try { append(JSON.parse(event.data)) } catch (_) { /* 忽略损坏日志行 */ }
      })
      source.onerror = () => {
        connected.value = false
        if (source) {
          try { source.close() } catch (_) {}
          source = null
        }
        scheduleReconnect()
      }
    } catch (_) {
      connected.value = false
      scheduleReconnect()
    }
  }

  function disconnect() {
    wanted = false
    if (retryTimer) {
      clearTimeout(retryTimer)
      retryTimer = null
    }
    if (source) {
      try { source.close() } catch (_) {}
      source = null
    }
    connected.value = false
  }

  return { entries, connected, panelOpen, unread, connect, disconnect, open, close, clear }
})
