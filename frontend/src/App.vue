<template>
  <RouterView v-slot="{ Component, route }">
    <NavBar v-if="route.meta.requiresAuth && !route.meta.focusMode">
      <component :is="Component" :key="route.path" />
    </NavBar>
    <component :is="Component" :key="route.path" v-else />
  </RouterView>
</template>

<script setup>
import NavBar from './components/NavBar.vue'
</script>
