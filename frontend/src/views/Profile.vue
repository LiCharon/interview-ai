<template>
  <main class="page-container profile-page">
    <header class="page-header">
      <div>
        <h1>个人中心</h1>
        <p>管理昵称、联系邮箱和你想练习的目标岗位。</p>
      </div>
    </header>

    <div v-if="loading" class="card profile-loading"><el-skeleton :rows="4" animated /></div>
    <div v-else-if="user.id" class="profile-layout">
      <section class="card profile-identity" aria-label="账号概览">
        <div class="profile-avatar" aria-hidden="true">{{ avatarInitial }}</div>
        <h2>{{ user.nickname || user.username }}</h2>
        <p v-if="user.nickname" class="profile-username">@{{ user.username }}</p>
        <dl>
          <div>
            <dt>求职意向</dt>
            <dd>{{ user.targetPosition || '未设置' }}</dd>
          </div>
          <div>
            <dt>联系邮箱</dt>
            <dd>{{ user.email || '未设置' }}</dd>
          </div>
        </dl>
      </section>

      <section class="card profile-settings">
        <h2>账号资料</h2>
        <el-form :model="form" label-position="top" size="large" @submit.prevent="handleSave">
          <div class="profile-fields">
            <el-form-item label="用户名">
              <el-input :model-value="user.username" disabled />
            </el-form-item>
            <el-form-item label="昵称">
              <el-input v-model="form.nickname" placeholder="设置昵称" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="form.email" placeholder="设置邮箱" autocomplete="email" />
            </el-form-item>
            <el-form-item label="求职意向">
              <el-input v-model="form.targetPosition" placeholder="如 Java 后端开发" />
            </el-form-item>
          </div>
          <div class="profile-actions">
            <el-button type="primary" native-type="submit" :loading="saving">保存修改</el-button>
          </div>
        </el-form>
      </section>
    </div>
    <div v-else class="card"><el-empty description="暂时无法加载个人资料" /></div>
  </main>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getUserInfo, updateUserInfo } from '../api/user'

const user = ref({})
const loading = ref(true)
const saving = ref(false)
const avatarInitial = computed(() => (user.value.nickname || user.value.username || '?').trim().slice(0, 1).toUpperCase())
const form = reactive({ nickname: '', email: '', targetPosition: '' })

onMounted(async () => {
  try {
    const res = await getUserInfo()
    user.value = res.data
    form.nickname = res.data.nickname || ''
    form.email = res.data.email || ''
    form.targetPosition = res.data.targetPosition || ''
  } catch { /* handled */ } finally {
    loading.value = false
  }
})

async function handleSave() {
  saving.value = true
  try {
    await updateUserInfo(form)
    user.value = { ...user.value, ...form }
    localStorage.setItem('username', user.value.nickname || user.value.username)
    ElMessage.success('保存成功')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.profile-layout {
  display: grid;
  grid-template-columns: minmax(0, .72fr) minmax(0, 1.6fr);
  align-items: start;
  gap: var(--space-lg);
}

.profile-identity, .profile-settings { margin-bottom: 0; }
.profile-identity h2, .profile-settings h2 { font-size: 18px; overflow-wrap: anywhere; }
.profile-identity {
  background: var(--color-primary-light);
}

.profile-avatar {
  display: grid;
  place-items: center;
  width: 60px;
  height: 60px;
  margin-bottom: 16px;
  border-radius: 18px;
  color: #fff;
  background: var(--color-primary);
  font-size: 25px;
  font-weight: 700;
}

.profile-username { margin-top: 4px; color: var(--color-text-secondary); overflow-wrap: anywhere; }
.profile-identity dl { display: grid; gap: 16px; margin-top: 22px; }
.profile-identity dl > div { border-top: 1px solid var(--color-border); padding-top: 12px; }
.profile-identity dt { color: var(--color-text-secondary); font-size: 12px; }
.profile-identity dd { margin-top: 3px; font-weight: 600; overflow-wrap: anywhere; }
.profile-settings h2 { margin-bottom: 18px; }
.profile-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 16px; }
.profile-actions { display: flex; justify-content: flex-end; border-top: 1px solid var(--color-border); padding-top: 16px; }

@media (max-width: 760px) {
  .profile-layout { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 460px) {
  .profile-fields { grid-template-columns: minmax(0, 1fr); }
}
</style>
