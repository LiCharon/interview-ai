<template>
  <div id="app">
    <router-view />
  </div>
</template>

<script setup>
// App 根组件，作为路由的容器
</script>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}
body {
  font-family: 'Helvetica Neue', Helvetica, 'PingFang SC', 'Microsoft YaHei', sans-serif;
  background-color: #f5f7fa;
  color: #333;
}
#app {
  min-height: 100vh;
}
</style>
