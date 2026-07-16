import axios from 'axios'
import { ElMessage } from 'element-plus'

// 创建 Axios 实例
const request = axios.create({
  baseURL: '/api',       // 开发时通过 Vite proxy 转发到 localhost:8080
  timeout: 120000        // AI 接口可能较慢，给 2 分钟超时
})

// 请求拦截器 — 自动带 JWT Token
request.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  error => Promise.reject(error)
)

// 响应拦截器 — 统一处理错误
request.interceptors.response.use(
  response => {
    const res = response.data
    // 如果后端返回的 code 不是 200，视为业务错误
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      // 401 未登录 / 1004 Token过期 → 清除登录状态，跳转登录页
      if (res.code === 401 || res.code === 1004) {
        localStorage.removeItem('token')
        localStorage.removeItem('username')
        localStorage.removeItem('userId')
        window.location.href = '/login'
      }
      return Promise.reject(new Error(res.message))
    }
    return res
  },
  error => {
    if (error.response) {
      const { status, data } = error.response
      // HTTP 401 → 清除登录状态，跳转登录页
      if (status === 401) {
        localStorage.removeItem('token')
        localStorage.removeItem('username')
        localStorage.removeItem('userId')
        window.location.href = '/login'
        return Promise.reject(error)
      }
      ElMessage.error(data?.message || `请求失败 (${status})`)
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请稍后重试')
    } else {
      ElMessage.error('网络异常，请检查网络连接')
    }
    return Promise.reject(error)
  }
)

export default request
