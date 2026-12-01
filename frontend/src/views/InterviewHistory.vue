<template>
  <main class="page-container">
    <header class="page-header">
      <div><h1>练习记录</h1><p>继续答题，或回看之前的评分与反馈。</p></div>
      <router-link class="studio-action studio-action-primary" to="/interview/create"><el-icon><Plus /></el-icon> 开始新练习</router-link>
    </header>

    <section class="card history-card" :aria-busy="loading" v-loading="loading">
      <header class="history-heading">
        <h2>全部练习</h2>
        <span v-if="!loading && !loadFailed">共 {{ total }} 场</span>
      </header>
      <div v-if="loadFailed" class="history-message" role="alert">
        <p>暂时无法读取练习记录。</p>
        <el-button @click="loadData()">重新加载</el-button>
      </div>
      <el-skeleton v-else-if="loading && !records.length" :rows="4" animated />
      <ul v-else-if="records.length" class="history-list">
        <li v-for="row in records" :key="row.id">
          <span class="history-icon"><el-icon><Document /></el-icon></span>
          <div class="history-title">
            <strong>{{ row.position || '面试练习' }}</strong>
            <span>{{ [row.company, row.mode === 'AGENT' ? 'AI 自主面试' : '固定流程', formatTime(row.createdAt || row.startedAt)].filter(Boolean).join(' · ') }}</span>
          </div>
          <div class="history-params">{{ difficultyLabel[row.difficulty] || row.difficulty || '—' }} · {{ row.questionCount ?? 0 }} 题</div>
          <span :class="scoreClass(row.avgScore)">{{ row.avgScore == null ? '—' : row.avgScore + ' 分' }}</span>
          <el-tag :type="interviewStatusType(row.status)" round>{{ interviewStatusLabel(row.status) }}</el-tag>
          <div class="history-actions">
            <router-link :to="interviewRecordLink(row)">{{ row.status === 'IN_PROGRESS' ? '继续答题' : '查看报告' }}</router-link>
            <el-button text type="danger" size="small" @click="handleDelete(row.id)">删除</el-button>
          </div>
        </li>
      </ul>
      <el-empty v-else description="还没有面试记录">
        <router-link class="studio-action studio-action-primary" to="/interview/create">开始第一次面试</router-link>
      </el-empty>
      <el-pagination v-if="!loadFailed && total > size" class="history-pagination"
        :disabled="loading" :current-page="page" :page-size="size" :total="total" :pager-count="5"
        layout="prev, pager, next" @current-change="loadData" />
    </section>
  </main>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { getInterviewHistory, deleteInterview } from '../api/interview'
import { interviewRecordLink, interviewStatusLabel, interviewStatusType } from '../utils/interviewRecord'

const records = ref([])
const page = ref(1)
const size = 10
const total = ref(0)
const loading = ref(true)
const loadFailed = ref(false)
const difficultyLabel = { EASY: '简单', MEDIUM: '中等', HARD: '困难' }

onMounted(() => loadData())

async function loadData(nextPage = page.value) {
  loading.value = true
  loadFailed.value = false
  page.value = nextPage
  try {
    const res = await getInterviewHistory(nextPage, size)
    records.value = res.data.records || []
    total.value = res.data.total || 0
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

async function handleDelete(id) {
  try {
    await ElMessageBox.confirm('确定删除这场面试及其报告吗？', '删除面试记录', { type: 'warning' })
    await deleteInterview(id)
    await loadData(records.value.length === 1 && page.value > 1 ? page.value - 1 : page.value)
  } catch {
    // 取消确认或由请求层展示错误。
  }
}

function formatTime(value) {
  return value?.slice(0, 16).replace('T', ' ')
}

function scoreClass(value) {
  if (value == null) return ''
  if (value >= 80) return 'score-high'
  if (value >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.history-heading, .history-message { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; }
.history-heading { padding-bottom: 14px; }
.history-heading h2 { font-size: 17px; }
.history-heading > span, .history-title > span, .history-params { color: var(--color-text-secondary); }
.history-message { padding-block: 15px; }
.history-list { list-style: none; }
.history-list > li {
  display: grid;
  grid-template-columns: auto minmax(110px, 1fr) auto 55px auto auto;
  align-items: center;
  gap: 12px;
  border-top: 1px solid var(--color-border);
  padding: 13px 0;
}
.history-title { display: grid; gap: 2px; overflow-wrap: anywhere; }
.history-title > span, .history-params { font-size: 13px; }
.history-icon { display: grid; width: 36px; height: 36px; place-items: center; border-radius: 10px; color: var(--color-primary); background: var(--color-primary-light); }
.history-actions { display: flex; align-items: center; gap: 6px; }
.history-actions a { font-weight: 650; text-decoration: none; }
.history-actions a:hover { text-decoration: underline; }
.history-pagination { justify-content: center; margin-top: 16px; }
@media (max-width: 1110px) and (min-width: 776px), (max-width: 650px) {
  .history-list > li { grid-template-columns: auto minmax(72px, 1fr) auto auto; gap: 8px; }
  .history-params { display: none; }
  .history-actions { grid-column: 2 / -1; }
}
</style>
