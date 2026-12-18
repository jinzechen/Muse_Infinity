import { defineStore } from 'pinia'
import { ref, watch } from 'vue'

function systemDark() {
  return typeof window !== 'undefined'
    && typeof window.matchMedia === 'function'
    && window.matchMedia('(prefers-color-scheme: dark)').matches
}

export const useThemeStore = defineStore('theme', () => {
  const dark = ref(systemDark())

  function apply() {
    if (typeof document !== 'undefined' && document.documentElement) {
      document.documentElement.classList.toggle('dark', dark.value)
    }
  }

  let media = null
  let listener = null
  function init() {
    apply()
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return
    if (media) return
    media = window.matchMedia('(prefers-color-scheme: dark)')
    dark.value = media.matches
    apply()
    listener = (event) => { dark.value = event.matches }
    if (media.addEventListener) media.addEventListener('change', listener)
  }

  watch(dark, apply)
  init()

  return { dark, apply, init }
})
