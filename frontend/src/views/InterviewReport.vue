<template>
  <div class="report-page">
    <NavBar />
    <div class="page-container" v-if="detail.recordId">
      <!-- 概览卡片 -->
      <div class="page-header">
        <h1>面试报告</h1>
        <p>{{ detail.position }}<template v-if="detail.company"> · {{ detail.company }}</template>
           · {{ labelMap[detail.jobType] || detail.jobType }}
           · {{ detail.startedAt?.substring(0, 10) }}</p>
      </div>

      <div class="stats-row">
        <div class="stat-card">
          <div class="stat-value" :class="scoreClass(detail.totalScore)">{{ detail.totalScore || '-' }}</div>
          <div class="stat-label">平均分</div>
        </div>
        <div class="stat-card">
          <div class="stat-value">{{ detail.questionCount }}</div>
          <div class="stat-label">总题数</div>
        </div>
        <div class="stat-card">
          <div class="stat-value">{{ detail.answeredCount }}</div>
          <div class="stat-label">已答</div>
        </div>
        <div class="stat-card">
          <div class="stat-value" :class="scoreClass(detail.totalScore)">{{ levelText }}</div>
          <div class="stat-label">评级</div>
        </div>
      </div>

      <!-- AI 报告 -->
      <div class="card" v-if="detail.report">
        <div class="ai-content" v-html="renderedReport"></div>
      </div>
      <div class="card" v-else-if="detail.status === 'IN_PROGRESS'">
        <el-result icon="warning" title="面试尚未结束" sub-title="请回到答题页完成所有题目后生成报告">
          <template #extra>
            <el-button type="primary" @click="$router.push(`/interview/${detail.recordId}`)">
              返回答题
            </el-button>
          </template>
        </el-result>
      </div>

      <!-- 各题得分 -->
      <div class="card" v-if="detail.questions?.length">
        <h3>各题得分明细</h3>
        <el-table :data="detail.questions" style="width:100%;margin-top:12px" stripe>
          <el-table-column prop="order" label="#" width="50" />
          <el-table-column prop="question" label="题目" show-overflow-tooltip />
          <el-table-column prop="type" label="类型" width="110">
            <template #default="{ row }">{{ typeLabel(row.type) }}</template>
          </el-table-column>
          <el-table-column prop="score" label="得分" width="80" align="center">
            <template #default="{ row }">
              <span :class="scoreClass(row.score)">{{ row.score ?? '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" align="center">
            <template #default="{ row }">
              <el-button size="small" text type="primary" @click="showDetail = row">
                查看反馈
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 反馈弹窗 -->
      <el-dialog v-model="showDetail" :title="`第${showDetail.order}题反馈`" width="600px">
        <div class="ai-content" v-if="showDetail.feedback">{{ showDetail.feedback }}</div>
        <el-divider v-if="showDetail.supplement" />
        <div class="ai-content" v-if="showDetail.supplement">
          <strong>补充知识点：</strong><br />{{ showDetail.supplement }}
        </div>
        <div v-if="!showDetail.feedback" style="color:var(--color-text-secondary)">暂无反馈</div>
      </el-dialog>

      <div style="display:flex;gap:12px;margin-top:20px">
        <el-button type="primary" size="large" @click="$router.push('/interview/create')">
          再练一次
        </el-button>
        <el-button size="large" @click="$router.push('/interview/history')">查看历史</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getInterviewDetail } from '../api/interview'
import NavBar from '../components/NavBar.vue'

const route = useRoute()
const detail = ref({})
const showDetail = ref({})

const labelMap = {
  DAILY_INTERN: '日常实习', TRANSFER_INTERN: '转正实习', FULLTIME: '全职'
}

const levelText = computed(() => {
  const s = detail.value.totalScore
  if (!s) return '-'
  if (s >= 85) return '优秀'
  if (s >= 70) return '良好'
  if (s >= 60) return '一般'
  return '需加强'
})

const renderedReport = computed(() => {
  if (!detail.value.report) return ''
  // 简单 Markdown 转 HTML
  return detail.value.report
    .replace(/## (.+)/g, '<h2>$1</h2>')
    .replace(/### (.+)/g, '<h3>$1</h3>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/- (.+)/g, '<li>$1</li>')
    .replace(/\n\n/g, '</p><p>')
    .replace(/\n/g, '<br>')
})

onMounted(async () => {
  try {
    const res = await getInterviewDetail(route.params.id)
    detail.value = res.data
  } catch { /* handled */ }
})

function typeLabel(t) {
  const m = { RESUME_DEEP_DIVE: '简历深挖', JD_GAP: 'JD缺口', TECH_BASIC: '技术基础', PROJECT: '项目经验', BEHAVIOR: '行为面试' }
  return m[t] || t
}

function scoreClass(s) {
  if (!s) return ''
  if (s >= 80) return 'score-high'
  if (s >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.report-page { min-height: 100vh; background: var(--color-bg); }

.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}
.stat-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 8px;
  padding: var(--space-lg);
  text-align: center;
}
.stat-value { font-size: 28px; font-weight: 700; }
.stat-label { font-size: var(--text-xs); color: var(--color-text-secondary); margin-top: var(--space-xs); }
</style>
