<template>
  <main class="auth-page">
    <div class="auth-layout">
      <aside class="auth-intro">
        <div class="auth-brand">
          <span class="auth-brand-icon"><el-icon><Microphone /></el-icon></span>
          <span>InterviewAI</span>
        </div>
        <div class="auth-intro-copy">
          <h2>把面试练在前面。</h2>
          <p>围绕你的简历和目标岗位，用一场场模拟面试找到下一步该练什么。</p>
        </div>
        <div class="auth-example" aria-hidden="true">
          <div class="auth-example-label"><el-icon><ChatDotRound /></el-icon> 模拟面试 · 项目经历</div>
          <p>如果接口响应突然变慢，你会从哪里开始排查？</p>
          <span><el-icon><Check /></el-icon> 从答题记录回看反馈</span>
        </div>
      </aside>

      <section class="auth-form-card" aria-labelledby="auth-title">
        <div class="auth-form-heading">
          <h1 id="auth-title">登录</h1>
          <p>登录后继续你的模拟面试和复盘。</p>
        </div>
        <el-form ref="formRef" :model="form" :rules="rules" size="large" label-position="top" @submit.prevent="handleLogin">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="输入用户名" autocomplete="username" :prefix-icon="User" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" placeholder="输入密码" autocomplete="current-password" :prefix-icon="Lock" show-password />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" native-type="submit" :loading="loading" class="auth-submit">
              {{ loading ? '登录中...' : '登录' }}
            </el-button>
          </el-form-item>
        </el-form>
        <p class="auth-footer">还没有账号？ <router-link to="/register">立即注册</router-link></p>
      </section>
    </div>
  </main>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import '../styles/auth.css'
import { User, Lock, ChatDotRound, Check, Microphone } from '@element-plus/icons-vue'
import { login } from '../api/user'

const router = useRouter()
const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  username: '',
  password: ''
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleLogin() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const res = await login(form)
    localStorage.setItem('token', res.data.token)
    localStorage.setItem('userId', res.data.userId)
    localStorage.setItem('username', res.data.username)
    localStorage.setItem('role', res.data.role || 'STUDENT')
    router.push('/')
  } catch {
    // 请求错误由统一拦截器提示。
  } finally {
    loading.value = false
  }
}
</script>
