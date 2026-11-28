<template>
  <div class="auth-page">
    <div class="auth-card">
      <h1 class="auth-title">创建账号</h1>
      <p class="auth-subtitle">注册后即可开始 AI 模拟面试</p>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="handleRegister">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名（3-50位）" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码（至少6位）" show-password />
        </el-form-item>
        <el-form-item prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="确认密码" show-password />
        </el-form-item>
        <el-form-item prop="isMaintainer">
          <el-checkbox v-model="form.isMaintainer">我是资料维护者</el-checkbox>
          <span class="form-hint">勾选后需填写维护码，普通学生不用勾选</span>
        </el-form-item>
        <el-form-item v-if="form.isMaintainer" prop="maintainerCode">
          <el-input v-model="form.maintainerCode" placeholder="维护码" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit" :loading="loading" style="width:100%">
            {{ loading ? '注册中...' : '注册' }}
          </el-button>
        </el-form-item>
      </el-form>

      <p class="auth-footer">
        已有账号？<router-link to="/login">去登录</router-link>
      </p>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { register } from '../api/user'

const router = useRouter()
const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  isMaintainer: false,
  maintainerCode: ''
})

const validateConfirm = (rule, value, callback) => {
  if (value !== form.password) {
    callback(new Error('两次密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名长度 3-50', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ],
  maintainerCode: [
    {
      validator: (rule, value, callback) => {
        if (form.isMaintainer && !value) {
          callback(new Error('请填写维护码'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

async function handleRegister() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await register({
      username: form.username,
      password: form.password,
      // 不勾选维护者时不上送维护码，避免后端把它当成维护者申请
      maintainerCode: form.isMaintainer ? form.maintainerCode : undefined
    })
    ElMessage.success(form.isMaintainer ? '维护者账号注册成功！请登录' : '注册成功！请登录')
    router.push('/login')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e8f0fe 0%, #f5f7fa 100%);
}
.auth-card {
  width: 400px;
  background: var(--color-surface);
  border-radius: 12px;
  padding: var(--space-2xl);
  box-shadow: 0 2px 12px rgba(0,0,0,0.06);
}
.auth-title {
  text-align: center;
  font-size: var(--text-xl);
  margin-bottom: var(--space-sm);
}
.auth-subtitle {
  text-align: center;
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  margin-bottom: var(--space-xl);
}
.auth-footer {
  text-align: center;
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}
.auth-footer a {
  color: var(--color-primary);
  text-decoration: none;
}
.form-hint {
  margin-left: 8px;
  font-size: 12px;
  color: var(--color-text-secondary);
}
</style>
