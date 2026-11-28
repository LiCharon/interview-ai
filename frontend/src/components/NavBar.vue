<template>
  <el-header class="navbar">
    <div class="navbar-left">
      <router-link to="/" class="logo">
        <el-icon :size="22"><Monitor /></el-icon>
        <span class="logo-text">AI面试模拟</span>
      </router-link>
    </div>
    <div class="navbar-center">
      <el-menu mode="horizontal" :default-active="activeMenu" router :ellipsis="false">
        <el-menu-item index="/">
          <el-icon><HomeFilled /></el-icon>首页
        </el-menu-item>
        <el-menu-item index="/interview/create">
          <el-icon><Edit /></el-icon>开始面试
        </el-menu-item>
        <el-menu-item index="/interview/history">
          <el-icon><Clock /></el-icon>面试历史
        </el-menu-item>
        <el-menu-item index="/experience">
          <el-icon><Collection /></el-icon>面经库
        </el-menu-item>
        <el-menu-item index="/knowledge">
          <el-icon><Notebook /></el-icon>知识库
        </el-menu-item>
        <el-menu-item v-if="isMaintainer" index="/bank/manage">
          <el-icon><Setting /></el-icon>题库维护
        </el-menu-item>
        <el-menu-item v-if="isMaintainer" index="/content/manage">
          <el-icon><Document /></el-icon>公共资料维护
        </el-menu-item>
      </el-menu>
    </div>
    <div class="navbar-right">
      <el-dropdown trigger="click">
        <span class="user-info">
          <el-avatar :size="32" icon="UserFilled" />
          <span class="username">{{ username }}</span>
          <el-icon><ArrowDown /></el-icon>
        </span>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="$router.push('/profile')">
              <el-icon><User /></el-icon>个人中心
            </el-dropdown-item>
            <el-dropdown-item divided @click="handleLogout">
              <el-icon><SwitchButton /></el-icon>退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </el-header>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => {
  if (route.path.startsWith('/interview/create')) return '/interview/create'
  if (route.path.startsWith('/interview/history')) return '/interview/history'
  if (route.path.startsWith('/knowledge')) return '/knowledge'
  return route.path
})

const username = localStorage.getItem('username') || '用户'
// 角色在登录时写入，改角色需重新登录（后端仍会兜底校验 7004）
const isMaintainer = localStorage.getItem('role') === 'MAINTAINER'

function handleLogout() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('userId')
  localStorage.removeItem('role')
  router.push('/login')
}
</script>

<style scoped>
.navbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
  padding: 0 var(--space-lg);
  height: 56px;
  position: sticky;
  top: 0;
  z-index: 100;
}

.navbar-left .logo {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  text-decoration: none;
  color: var(--color-primary);
  font-weight: 600;
  font-size: var(--text-base);
}

.navbar-center :deep(.el-menu) {
  border-bottom: none;
  background: transparent;
}
.navbar-center :deep(.el-menu-item) {
  height: 56px;
  line-height: 56px;
}

.navbar-right .user-info {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  cursor: pointer;
  padding: var(--space-xs) var(--space-sm);
  border-radius: 6px;
}
.navbar-right .user-info:hover {
  background: var(--color-bg);
}
.username {
  font-size: var(--text-sm);
}
</style>
