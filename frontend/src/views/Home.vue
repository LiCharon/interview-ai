<template>
  <div class="home-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <h1>你好，{{ username }}</h1>
        <p>准备好面试了吗？AI 将根据你的简历和岗位 JD，模拟真实面试场景</p>
      </div>

      <!-- 快捷入口 -->
      <div class="quick-actions">
        <div class="action-card primary" @click="$router.push('/interview/create')">
          <el-icon :size="36"><Edit /></el-icon>
          <div class="action-title">开始模拟面试</div>
          <div class="action-desc">输入岗位JD + 简历，AI 为你出题</div>
        </div>
        <div class="action-card" @click="$router.push('/interview/history')">
          <el-icon :size="36"><Clock /></el-icon>
          <div class="action-title">面试历史</div>
          <div class="action-desc">查看过往面试记录与报告</div>
        </div>
        <div class="action-card" @click="$router.push('/experience')">
          <el-icon :size="36"><Collection /></el-icon>
          <div class="action-title">面经知识库</div>
          <div class="action-desc">搜索真实面经，AI 帮你总结</div>
        </div>
      </div>

      <!-- 最近的面试 -->
      <div class="card" v-if="recentList.length">
        <h3 style="margin-bottom:12px">最近的面试</h3>
        <el-table :data="recentList" stripe>
          <el-table-column prop="position" label="岗位" />
          <el-table-column prop="company" label="公司">
            <template #default="{ row }">{{ row.company || '-' }}</template>
          </el-table-column>
          <el-table-column prop="totalScore" label="得分" width="80" align="center">
            <template #default="{ row }">
              <span :class="scoreClass(row.totalScore)">{{ row.totalScore ?? '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.status === 'COMPLETED'" type="success" size="small">已完成</el-tag>
              <el-tag v-else type="warning" size="small">进行中</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" align="center">
            <template #default="{ row }">
              <el-button size="small" type="primary" text
                         @click="$router.push(row.status === 'COMPLETED'
                           ? `/interview/${row.id}/report`
                           : `/interview/${row.id}`)">
                {{ row.status === 'COMPLETED' ? '查看报告' : '继续答题' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import NavBar from '../components/NavBar.vue'
import { getInterviewHistory } from '../api/interview'

const username = localStorage.getItem('username') || '用户'
const recentList = ref([])

onMounted(async () => {
  try {
    const res = await getInterviewHistory(1, 5)
    recentList.value = res.data.records || []
  } catch { /* 首页加载失败不影响使用 */ }
})

function scoreClass(s) {
  if (!s) return ''
  if (s >= 80) return 'score-high'
  if (s >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.home-page { min-height: 100vh; background: var(--color-bg); }

.quick-actions {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--space-md);
  margin-bottom: var(--space-xl);
}
.action-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 8px;
  padding: var(--space-xl);
  text-align: center;
  cursor: pointer;
  transition: box-shadow 0.2s, transform 0.2s;
}
.action-card:hover {
  box-shadow: 0 4px 16px rgba(0,0,0,0.08);
  transform: translateY(-2px);
}
.action-card.primary {
  border-color: var(--color-primary);
  background: var(--color-primary-light);
}
.action-title { font-size: var(--text-base); font-weight: 600; margin: var(--space-sm) 0; }
.action-desc { font-size: var(--text-xs); color: var(--color-text-secondary); }
</style>
