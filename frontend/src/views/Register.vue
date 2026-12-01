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
          <h1 id="auth-title">创建账号</h1>
          <p>创建账号后即可开始模拟面试，记录练习进展。</p>
        </div>
        <el-form ref="formRef" :model="form" :rules="rules" size="large" label-position="top" @submit.prevent="handleRegister">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="3–50 个字符" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" placeholder="至少 6 个字符" autocomplete="new-password" show-password />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入密码" autocomplete="new-password" show-password />
          </el-form-item>
          <el-form-item prop="isMaintainer">
            <el-checkbox v-model="form.isMaintainer">我是资料维护者</el-checkbox>
            <p class="auth-hint">资料维护者需要填写维护码。</p>
          </el-form-item>
          <el-form-item v-if="form.isMaintainer" label="维护码" prop="maintainerCode">
            <el-input v-model="form.maintainerCode" placeholder="输入维护码" show-password />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" native-type="submit" :loading="loading" class="auth-submit">
              {{ loading ? '注册中...' : '注册' }}
            </el-button>
          </el-form-item>
        </el-form>
        <p class="auth-footer">已有账号？ <router-link to="/login">去登录</router-link></p>
      </section>
    </div>
  </main>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import '../styles/auth.css'
import { ChatDotRound, Check, Microphone } from '@element-plus/icons-vue'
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
  } catch {
    // 请求错误由统一拦截器提示。
  } finally {
    loading.value = false
  }
}
</script>
