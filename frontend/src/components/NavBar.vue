<template>
  <div class="studio-shell" @keydown.esc="menuOpen = false">
    <aside class="studio-sidebar" :class="{ 'is-open': menuOpen }" aria-label="工作台导航">
      <router-link to="/" class="studio-brand" @click="menuOpen = false">
        <span class="studio-brand-mark"><el-icon><Microphone /></el-icon></span>
        <span>Interview<span>AI</span><small>面试练习室</small></span>
      </router-link>

      <nav class="studio-nav">
        <section v-for="group in menuGroups" :key="group.label" :aria-label="group.label">
          <p>{{ group.label }}</p>
          <router-link v-for="item in group.items" :key="item.to" :to="item.to"
            :class="{ 'studio-active': isActive(item.to) }" @click="menuOpen = false">
            <el-icon><component :is="item.icon" /></el-icon><span>{{ item.text }}</span>
          </router-link>
        </section>
      </nav>

      <el-dropdown class="studio-account" trigger="click" placement="top-start">
        <button class="studio-account-button" type="button" aria-label="账户菜单">
          <span class="studio-avatar">{{ username.slice(0, 1).toUpperCase() }}</span>
          <span class="studio-account-name">{{ username }}</span>
          <el-icon><ArrowDown /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="router.push('/profile')"><el-icon><User /></el-icon>个人中心</el-dropdown-item>
            <el-dropdown-item divided @click="handleLogout"><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </aside>

    <button v-if="menuOpen" type="button" class="studio-scrim" aria-label="关闭导航" @click="menuOpen = false"></button>

    <div class="studio-main">
      <header class="studio-topbar">
        <div class="studio-location">
          <button class="studio-menu-button" type="button" aria-label="打开导航"
            :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
            <el-icon><Expand /></el-icon>
          </button>
          <span>{{ route.meta.title }}</span>
        </div>
        <router-link v-if="route.path !== '/interview/create'" class="studio-quick-start" to="/interview/create">
          <el-icon><Plus /></el-icon> 新建练习
        </router-link>
      </header>
      <div class="studio-content"><slot /></div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const menuOpen = ref(false)
const username = ref('用户')
const isMaintainer = ref(false)

watch(() => route.path, () => {
  username.value = localStorage.getItem('username') || '用户'
  isMaintainer.value = localStorage.getItem('role') === 'MAINTAINER'
  menuOpen.value = false
}, { immediate: true })

const menuGroups = computed(() => {
  const groups = [
    { label: '面试训练', items: [
      { to: '/', text: '训练工作台', icon: 'Grid' },
      { to: '/interview/create', text: '开始面试', icon: 'Microphone' },
      { to: '/interview/history', text: '练习记录', icon: 'Clock' }
    ] },
    { label: '备考资料', items: [
      { to: '/experience', text: '面经库', icon: 'Collection' },
      { to: '/knowledge', text: '我的笔记', icon: 'Notebook' }
    ] }
  ]
  if (isMaintainer.value) groups.push({ label: '内容维护', items: [
    { to: '/bank/manage', text: '题库维护', icon: 'Files' },
    { to: '/content/manage', text: '公共资料', icon: 'Document' }
  ] })
  return groups
})

function isActive(path) {
  return route.path === path ||
    (path === '/knowledge' && route.path.startsWith('/knowledge/')) ||
    (path === '/interview/history' && route.name === 'InterviewReport')
}

function handleLogout() {
  for (const key of ['token', 'username', 'userId', 'role']) localStorage.removeItem(key)
  router.push('/login')
}
</script>
