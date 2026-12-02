<template>
  <main class="page-container workspace">
    <section class="training-hero" aria-labelledby="training-title">
      <div class="hero-copy">
        <h1 id="training-title">面试练习室</h1>
        <p>选一个目标岗位，带着简历练一场。</p>
        <div class="hero-actions">
          <router-link class="studio-action studio-action-primary" to="/interview/create">开始模拟面试</router-link>
        </div>
      </div>

      <figure class="scenario-preview">
        <figcaption>场景题示例</figcaption>
        <p class="scenario-question">接口收到重复请求，你会怎么处理？</p>
        <dl class="role-focus">
          <div><dt>Java 后端</dt><dd>异常处理、幂等</dd></div>
          <div><dt>Web 前端</dt><dd>状态时序、交互边界</dd></div>
          <div><dt>AI 应用开发</dt><dd>验证依据、失败恢复</dd></div>
        </dl>
      </figure>
    </section>

    <section class="training-overview" aria-labelledby="overview-title" :aria-busy="loading" v-loading="loading">
      <header class="section-heading"><h2 id="overview-title">训练概览</h2></header>
      <div v-if="loadFailed" class="card overview-message" role="alert">
        <div><h3>暂时无法读取训练数据</h3></div>
        <el-button @click="loadDashboard">重新加载</el-button>
      </div>
      <template v-else>
        <dl class="stats-row">
          <div class="stat-card">
            <dt>面试总场次</dt>
            <dd>{{ loading ? '—' : data.totalInterviews || 0 }}</dd>
          </div>
          <div class="stat-card">
            <dt>平均得分</dt>
            <dd :class="scoreClass(data.avgScore)">{{ data.completedCount ? data.avgScore ?? '—' : '—' }}</dd>
          </div>
          <div class="stat-card">
            <dt>已完成</dt>
            <dd>{{ loading ? '—' : data.completedCount || 0 }}</dd>
          </div>
          <div class="stat-card">
            <dt>进行中</dt>
            <dd>{{ loading ? '—' : data.inProgressCount || 0 }}</dd>
          </div>
        </dl>

        <template v-if="hasData">
          <div class="overview-grid">
            <section class="card">
              <header class="panel-heading">
                <h3>最近练习</h3>
                <router-link to="/interview/history">全部记录</router-link>
              </header>
              <ul v-if="data.recentInterviews?.length" class="recent-list">
                <li v-for="row in data.recentInterviews" :key="row.id">
                  <div class="recent-role">
                    <strong>{{ row.position }}</strong>
                    <span v-if="row.company">{{ row.company }}</span>
                  </div>
                  <span class="recent-score" :class="scoreClass(row.avgScore)">{{ row.avgScore == null ? '—' : row.avgScore + ' 分' }}</span>
                  <el-tag :type="interviewStatusType(row.status)" round>
                    {{ interviewStatusLabel(row.status) }}
                  </el-tag>
                  <router-link :to="interviewRecordLink(row)">{{ row.status === 'IN_PROGRESS' ? '继续答题' : '查看报告' }}</router-link>
                </li>
              </ul>
              <p v-else class="chart-empty">暂无面试记录</p>
            </section>
            <section class="card">
              <h3>高频薄弱点</h3>
              <ol v-if="data.weakTopics?.length" class="weak-list">
                <li v-for="wt in data.weakTopics" :key="wt.topic">
                  <span>{{ wt.topic }}</span>
                  <el-tag size="small" round>{{ wt.count }} 次</el-tag>
                </li>
              </ol>
              <p v-else class="chart-empty">完成练习后可逐步积累薄弱点。</p>
            </section>
          </div>

          <div class="overview-grid charts-row">
            <PositionGrowth :positions="data.positionGrowth" />
            <section class="card">
              <h3>分数分布</h3>
              <div v-if="hasScoreDist" ref="pieChartRef" class="chart-box" role="img" aria-label="已完成面试分数分布环形图"></div>
              <p v-else class="chart-empty">暂无已完成面试</p>
            </section>
          </div>
        </template>

        <div v-else-if="!loading" class="card overview-message empty-guide">
          <div><h3>还没有面试记录</h3><p>完成第一场练习后，可以在这里回看表现。</p></div>
        </div>
      </template>
    </section>
  </main>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import PositionGrowth from '../components/PositionGrowth.vue'
import { getDashboard } from '../api/dashboard'
import { interviewRecordLink, interviewStatusLabel, interviewStatusType } from '../utils/interviewRecord'

const loading = ref(true)
const loadFailed = ref(false)
const data = reactive({
  totalInterviews: 0,
  avgScore: null,
  completedCount: 0,
  inProgressCount: 0,
  scoreDistribution: {},
  positionGrowth: [],
  weakTopics: [],
  recentInterviews: []
})

const hasData = computed(() => data.totalInterviews > 0)
const hasScoreDist = computed(() => {
  const d = data.scoreDistribution
  return d && (d.excellent || d.good || d.average || d.poor)
})

const pieChartRef = ref(null)
let pieChart = null
let resizeObserver = null

onMounted(loadDashboard)

async function loadDashboard() {
  loading.value = true
  loadFailed.value = false
  try {
    const res = await getDashboard()
    Object.assign(data, res.data)
    await nextTick()
    if (hasData.value) {
      if (hasScoreDist.value) renderPieChart()
      resizeObserver = new ResizeObserver(() => {
        pieChart?.resize()
      })
      if (pieChartRef.value) resizeObserver.observe(pieChartRef.value)
    }
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

onUnmounted(() => {
  resizeObserver?.disconnect()
  pieChart?.dispose()
})

function renderPieChart() {
  if (!pieChartRef.value) return
  if (pieChart) pieChart.dispose()
  const d = data.scoreDistribution
  pieChart = echarts.init(pieChartRef.value)
  pieChart.setOption({
    animation: false,
    textStyle: { fontFamily: getComputedStyle(pieChartRef.value).fontFamily },
    tooltip: { trigger: 'item', confine: true, formatter: '{b}: {c}次 ({d}%)' },
    legend: { bottom: 0, textStyle: { fontSize: 11 } },
    series: [{
      type: 'pie',
      radius: ['59%', '80%'],
      center: ['50%', '45%'],
      avoidLabelOverlap: false,
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold' } },
      data: [
        { value: d.excellent || 0, name: '优秀(>=85)', itemStyle: { color: '#276d5e' } },
        { value: d.good || 0, name: '良好(70-84)', itemStyle: { color: '#527d9c' } },
        { value: d.average || 0, name: '一般(60-69)', itemStyle: { color: '#a17949' } },
        { value: d.poor || 0, name: '需加强(<60)', itemStyle: { color: '#a66b74' } }
      ].filter(d => d.value > 0)
    }]
  })
}

function scoreClass(s) {
  if (s == null) return ''
  if (s >= 80) return 'score-high'
  if (s >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.training-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  align-items: center;
  gap: clamp(24px, 6vw, 92px);
  padding: clamp(24px, 4.5vw, 64px);
  border: 1px solid var(--color-border);
  border-radius: 15px;
  background: var(--color-surface);
}
.hero-copy h1 {
  color: var(--color-text);
  font-size: clamp(34px, 4.5vw, 58px);
  font-weight: 700;
  line-height: 1.16;
}
.hero-copy p { margin-top: 12px; color: var(--color-text-secondary); font-size: 16px; }
.hero-actions { margin-top: 25px; }
.hero-actions a { min-height: 44px; padding-inline: 16px; }
.scenario-preview { min-width: 0; padding-inline-start: clamp(16px, 2.4vw, 32px); border-inline-start: 1px solid var(--color-border); }
.scenario-preview figcaption { color: var(--color-text-secondary); font-size: 13px; }
.scenario-question { margin: 6px 0 13px; font-size: clamp(16px, 1.45vw, 20px); font-weight: 650; line-height: 1.45; }
.role-focus > div {
  display: grid;
  grid-template-columns: minmax(94px, .8fr) minmax(0, 1fr);
  gap: 8px;
  padding-block: 5px;
  font-size: 13px;
}
.role-focus dt { font-weight: 650; }
.role-focus dd { color: var(--color-text-secondary); }

.training-overview { margin-top: clamp(29px, 4vw, 48px); }
.section-heading { margin-bottom: 14px; }
.section-heading h2 { font-size: 21px; font-weight: 700; }
.stats-row, .overview-grid { display: grid; margin-bottom: 20px; }
.stats-row {
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
}
.stat-card { padding: 16px clamp(12px, 2vw, 24px); }
.stat-card + .stat-card { border-inline-start: 1px solid var(--color-border); }
.stat-card dt { color: var(--color-text-secondary); }
.stat-card dd { margin-top: 4px; font-size: 26px; font-weight: 700; font-variant-numeric: tabular-nums; }
.overview-grid { gap: 20px; }

.overview-grid { grid-template-columns: minmax(0, 1.7fr) minmax(0, 1fr); }
.workspace .card { margin-bottom: 0; }
.workspace .card h3 { font-size: 16px; }
.panel-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.panel-heading a, .recent-list a { color: var(--color-primary); font-weight: 650; text-decoration: none; }
.panel-heading a:hover, .recent-list a:hover { text-decoration: underline; }
.recent-list, .weak-list { margin-top: 11px; list-style: none; }
.recent-list li, .weak-list li { display: grid; align-items: center; gap: 11px; padding: 13px 0; border-top: 1px solid var(--color-border); }
.recent-list li { grid-template-columns: minmax(0, 1fr) auto auto auto; }
.recent-role { display: grid; gap: 1px; overflow-wrap: anywhere; }
.recent-role span { color: var(--color-text-secondary); font-size: 12px; }
.recent-score { white-space: nowrap; font-variant-numeric: tabular-nums; }
.weak-list li { grid-template-columns: minmax(0, 1fr) auto; overflow-wrap: anywhere; }
.chart-box { width: 100%; height: 249px; margin-top: 8px; overflow: hidden; }
.chart-empty { padding: 17px 0 10px; color: var(--color-text-secondary); }
.overview-message { display: flex; align-items: center; justify-content: space-between; gap: 14px; }
.overview-message p { margin-top: 4px; color: var(--color-text-secondary); }
.empty-guide { justify-content: flex-start; }

@media (max-width: 1030px) and (min-width: 776px), (max-width: 650px) {
  .training-hero, .overview-grid { grid-template-columns: minmax(0, 1fr); }
  .scenario-preview { padding: 18px 0 0; border: 0; border-top: 1px solid var(--color-border); }
}
@media (max-width: 560px) {
  .training-hero { padding: 22px; gap: 22px; }
  .stats-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .stat-card:nth-child(3) { border-inline-start: 0; }
  .stat-card:nth-child(n + 3) { border-top: 1px solid var(--color-border); }
  .recent-list li { gap: 7px; font-size: 13px; }
}
</style>
