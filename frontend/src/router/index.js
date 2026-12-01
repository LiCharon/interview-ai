import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('../views/Register.vue'),
    meta: { title: '注册' }
  },
  {
    path: '/',
    name: 'Home',
    component: () => import('../views/Home.vue'),
    meta: { title: '训练工作台', requiresAuth: true }
  },
  {
    path: '/interview/create',
    name: 'InterviewCreate',
    component: () => import('../views/InterviewCreate.vue'),
    meta: { title: '开始面试', requiresAuth: true }
  },
  {
    path: '/interview/:id',
    name: 'InterviewRoom',
    component: () => import('../views/InterviewRoom.vue'),
    meta: { title: '模拟面试', requiresAuth: true, focusMode: true }
  },
  {
    path: '/interview/:id/report',
    name: 'InterviewReport',
    component: () => import('../views/InterviewReport.vue'),
    meta: { title: '面试报告', requiresAuth: true }
  },
  {
    path: '/interview/agent/:id',
    name: 'InterviewAgentRoom',
    component: () => import('../views/InterviewAgentRoom.vue'),
    meta: { title: 'AI 面试官', requiresAuth: true, focusMode: true }
  },
  {
    path: '/interview/history',
    name: 'InterviewHistory',
    component: () => import('../views/InterviewHistory.vue'),
    meta: { title: '面试历史', requiresAuth: true }
  },
  {
    path: '/experience',
    name: 'ExperienceList',
    component: () => import('../views/ExperienceList.vue'),
    meta: { title: '面经知识库', requiresAuth: true }
  },
  {
    path: '/knowledge',
    name: 'KnowledgeList',
    component: () => import('../views/KnowledgeList.vue'),
    meta: { title: '个人知识库', requiresAuth: true }
  },
  {
    path: '/knowledge/create',
    name: 'KnowledgeCreate',
    component: () => import('../views/KnowledgeCreate.vue'),
    meta: { title: '新建笔记', requiresAuth: true }
  },
  {
    path: '/knowledge/:id',
    name: 'KnowledgeDetail',
    component: () => import('../views/KnowledgeDetail.vue'),
    meta: { title: '笔记详情', requiresAuth: true }
  },
  {
    path: '/knowledge/:id/edit',
    name: 'KnowledgeEdit',
    component: () => import('../views/KnowledgeCreate.vue'),
    meta: { title: '编辑笔记', requiresAuth: true }
  },
  {
    path: '/bank/manage',
    name: 'BankManage',
    component: () => import('../views/BankManage.vue'),
    meta: { title: '题库维护', requiresAuth: true, requiresMaintainer: true }
  },
  {
    path: '/content/manage',
    name: 'ContentManage',
    component: () => import('../views/ContentManage.vue'),
    meta: { title: '公共资料维护', requiresAuth: true, requiresMaintainer: true }
  },
  {
    path: '/profile',
    name: 'Profile',
    component: () => import('../views/Profile.vue'),
    meta: { title: '个人中心', requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：未登录跳登录页；维护者页面再校验角色（服务端仍会兜底 7004）
router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} - AI面试模拟` : 'AI面试模拟系统'
  const token = localStorage.getItem('token')
  if (to.meta.requiresAuth && !token) {
    next('/login')
  } else if (to.meta.requiresMaintainer && localStorage.getItem('role') !== 'MAINTAINER') {
    next('/')
  } else {
    next()
  }
})

export default router
