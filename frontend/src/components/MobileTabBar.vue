<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const tabs = [
  { path: '/', label: '概览', icon: 'Odometer' },
  { path: '/register', label: '注册', icon: 'VideoPlay' },
  { path: '/registered', label: '结果', icon: 'CircleCheck' },
  { path: '/failed', label: '失败重试', icon: 'Warning' },
  { path: '/settings/2fa', label: '2FA', icon: 'Key' },
]
const active = computed(() => {
  const match = tabs.find((t) => t.path !== '/' && route.path.startsWith(t.path))
  return match ? match.path : route.path === '/' ? '/' : ''
})
</script>

<template>
  <nav class="tabbar" aria-label="主导航">
    <router-link
      v-for="tab in tabs" :key="tab.path" :to="tab.path"
      class="tabitem" :class="{ active: active === tab.path }"
      :aria-current="active === tab.path ? 'page' : undefined"
    >
      <el-icon :size="22"><component :is="tab.icon" /></el-icon>
      <span>{{ tab.label }}</span>
    </router-link>
  </nav>
</template>

<style scoped>
.tabbar {
  position: fixed;
  left: 0; right: 0; bottom: 0;
  z-index: 40;
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  padding: 6px 8px calc(6px + env(safe-area-inset-bottom, 0px));
  background: var(--glass-bg);
  border-top: 1px solid var(--separator);
  backdrop-filter: saturate(180%) blur(20px);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
}
.tabitem {
  min-height: 52px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  border-radius: 12px;
  color: var(--label-2);
  font-size: 11px;
  line-height: 1.2;
  text-decoration: none;
}
.tabitem.active { color: var(--accent-text); font-weight: 600; }
.tabitem:active { background: var(--fill-2); }
</style>
