<template>
  <div class="profile-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <h1>个人中心</h1>
      </div>

      <div class="card" v-if="user.id">
        <el-form :model="form" label-width="100px" size="large">
          <el-form-item label="用户名">
            <el-input :model-value="user.username" disabled />
          </el-form-item>
          <el-form-item label="昵称">
            <el-input v-model="form.nickname" placeholder="设置昵称" />
          </el-form-item>
          <el-form-item label="邮箱">
            <el-input v-model="form.email" placeholder="设置邮箱" />
          </el-form-item>
          <el-form-item label="求职意向">
            <el-input v-model="form.targetPosition" placeholder="如：Java后端开发" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="handleSave">保存修改</el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="card">
        <h3 style="margin-bottom:12px">使用统计</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="用户名">{{ user.username }}</el-descriptions-item>
          <el-descriptions-item label="求职意向">{{ user.targetPosition || '未设置' }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { getUserInfo, updateUserInfo } from '../api/user'

const user = ref({})
const saving = ref(false)
const form = reactive({ nickname: '', email: '', targetPosition: '' })

onMounted(async () => {
  try {
    const res = await getUserInfo()
    user.value = res.data
    form.nickname = res.data.nickname || ''
    form.email = res.data.email || ''
    form.targetPosition = res.data.targetPosition || ''
  } catch { /* handled */ }
})

async function handleSave() {
  saving.value = true
  try {
    await updateUserInfo(form)
    user.value.nickname = form.nickname || user.value.nickname
    localStorage.setItem('username', user.value.nickname || user.value.username)
    ElMessage.success('保存成功')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.profile-page { min-height: 100vh; background: var(--color-bg); }
</style>
