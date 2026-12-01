<template>
  <main class="page-container workspace">
    <header class="page-header">
      <div>
        <h1>面试练习室</h1>
        <p>按岗位练习，读反馈，再针对薄弱点练一轮。</p>
      </div>
    </header>

    <section class="training-hero" aria-labelledby="training-title">
      <div class="hero-copy">
        <span class="hero-label"><el-icon><Microphone /></el-icon> 模拟面试</span>
        <h2 id="training-title">准备好下一场<br class="hero-break">技术面试。</h2>
        <p>带上目标岗位和简历，从实际场景开始练习。</p>
        <div class="hero-actions">
          <router-link class="studio-action studio-action-primary" to="/interview/create">开始模拟面试</router-link>
          <router-link class="studio-action history-link" to="/interview/history">查看记录</router-link>
        </div>
      </div>

      <figure class="scenario-preview">
        <figcaption><span class="scenario-icon"><el-icon><ChatLineRound /></el-icon></span> 场景题评分示例</figcaption>
        <p class="scenario-question">接口收到了重复请求，你会怎么定位和处理？</p>
        <dl class="role-focus">
          <div><dt><el-icon><Coin /></el-icon> Java 后端</dt><dd>异常处理、幂等</dd></div>
          <div><dt><el-icon><Monitor /></el-icon> Web 前端</dt><dd>状态时序、交互边界</dd></div>
          <div><dt><el-icon><MagicStick /></el-icon> AI 应用开发</dt><dd>验证依据、失败恢复</dd></div>
        </dl>
      </figure>
    </section>

    <section class="training-overview" aria-labelledby="overview-title" :aria-busy="loading" v-loading="loading">
      <header class="section-heading"><h2 id="overview-title">训练概览</h2></header>
      <div v-if="loadFailed" class="card overview-message" role="alert">
        <div><h3>暂时无法读取训练数据</h3><p>重试即可重新加载统计和最近记录。</p></div>
        <el-button @click="loadDashboard">重新加载</el-button>
      </div>
      <template v-else>
        <dl class="stats-row">
          <div class="stat-card">
            <dt><el-icon><TrendCharts /></el-icon> 面试总场次</dt>
            <dd>{{ loading ? '—' : data.totalInterviews || 0 }}</dd>
          </div>
          <div class="stat-card">
            <dt><el-icon><Medal /></el-icon> 平均得分</dt>
            <dd :class="scoreClass(data.avgScore)">{{ data.completedCount ? data.avgScore ?? '—' : '—' }}</dd>
          </div>
          <div class="stat-card">
            <dt><el-icon><CircleCheck /></el-icon> 已完成</dt>
            <dd>{{ loading ? '—' : data.completedCount || 0 }}</dd>
          </div>
          <div class="stat-card">
            <dt><el-icon><Clock /></el-icon> 进行中</dt>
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
                  <span class="recent-icon"><el-icon><Document /></el-icon></span>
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
          <span class="recent-icon"><el-icon><Document /></el-icon></span>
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
        { value: d.excellent || 0, name: '优秀(>=85)', itemStyle: { color: '#20856e' } },
        { value: d.good || 0, name: '良好(70-84)', itemStyle: { color: '#6653e0' } },
        { value: d.average || 0, name: '一般(60-69)', itemStyle: { color: '#b16f29' } },
        { value: d.poor || 0, name: '需加强(<60)', itemStyle: { color: '#bd5661' } }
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
  position: relative;
  isolation: isolate;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, .96fr);
  align-items: center;
  gap: clamp(20px, 4vw, 68px);
  overflow: hidden;
  padding: clamp(24px, 4.3vw, 59px);
  border: 1px solid #e5defa;
  border-radius: 22px;
  background: #ede8ff;
}
.training-hero::before {
  position: absolute;
  z-index: -1;
  inset: 0 0 0 45%;
  background: radial-gradient(#9783dc45 1px, transparent 1px) 0 0 / 16px 16px;
  mask-image: linear-gradient(90deg, transparent, #000 50%);
  content: '';
}
.hero-label, .scenario-preview figcaption { display: flex; align-items: center; gap: 8px; font-weight: 700; }
.hero-label { margin-bottom: 11px; color: #4c3aa6; font-size: 13px; }
.hero-label .el-icon { font-size: 17px; }
.hero-copy h2 {
  margin-bottom: 13px;
  color: #211735;
  font-size: clamp(32px, 4.7vw, 65px);
  letter-spacing: -.045em;
  font-weight: 780;
  line-height: 1.08;
}
.hero-copy p { color: #554669; font-size: clamp(14px, 1.25vw, 16px); }
.hero-actions { display: flex; flex-wrap: wrap; gap: 9px; margin-top: 20px; }
.hero-actions a { min-height: 42px; padding-inline: 15px; }
.history-link { background: #ffffff8c; border-color: #ded4f6; }
.scenario-preview {
  position: relative;
  min-width: 0;
  padding: clamp(16px, 2.2vw, 26px);
  border: 1px solid #e2dcef;
  border-radius: 17px;
  background: #fff;
  box-shadow: 8px 8px 0 #ded4f8;
}
.scenario-preview figcaption { color: #51418a; font-size: 13px; }
.scenario-icon, .recent-icon {
  display: grid;
  flex: 0 0 30px;
  width: 30px;
  height: 30px;
  place-items: center;
  background: var(--color-primary-light);
  border-radius: 9px;
  color: var(--color-primary);
  font-size: 16px;
}
.scenario-question { margin: 13px 0 14px; font-size: clamp(16px, 1.55vw, 23px); font-weight: 700; line-height: 1.45; }
.role-focus > div {
  display: grid;
  grid-template-columns: minmax(106px, .9fr) minmax(0, 1fr);
  align-items: center;
  gap: 7px;
  padding: 8px 0;
  border-top: 1px solid #eeeaf5;
  font-size: 13px;
}
.role-focus dt { display: flex; align-items: center; gap: 7px; font-weight: 650; }
.role-focus dt .el-icon { color: #6752b8; flex: 0 0 auto; }
.role-focus dd { color: var(--color-text-secondary); }

.training-overview { margin-top: 25px; }
.section-heading { margin-bottom: 12px; }
.section-heading h2 { font-size: 21px; }
.stats-row, .overview-grid { display: grid; gap: 13px; margin-bottom: 15px; }
.stats-row { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.stat-card { padding: 14px 16px; border: 1px solid var(--color-border); border-radius: 14px; background: var(--color-surface); }
.stat-card dt { display: flex; align-items: center; gap: 7px; color: var(--color-text-secondary); }
.stat-card dt .el-icon { color: var(--color-primary); font-size: 16px; }
.stat-card dd { margin-top: 4px; font-size: 27px; font-weight: 720; font-variant-numeric: tabular-nums; }

.overview-grid { grid-template-columns: minmax(0, 1.7fr) minmax(0, 1fr); }
.workspace .card { margin-bottom: 0; }
.workspace .card h3 { font-size: 16px; }
.panel-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.panel-heading a, .recent-list a { color: var(--color-primary); font-weight: 650; text-decoration: none; }
.panel-heading a:hover, .recent-list a:hover { text-decoration: underline; }
.recent-list, .weak-list { margin-top: 11px; list-style: none; }
.recent-list li, .weak-list li { display: grid; align-items: center; gap: 10px; padding: 10px 0; border-top: 1px solid var(--color-border); }
.recent-list li { grid-template-columns: auto minmax(0, 1fr) auto auto auto; }
.recent-role { display: grid; gap: 1px; overflow-wrap: anywhere; }
.recent-role span { color: var(--color-text-secondary); font-size: 12px; }
.recent-score { white-space: nowrap; font-variant-numeric: tabular-nums; }
.weak-list li { grid-template-columns: minmax(0, 1fr) auto; overflow-wrap: anywhere; }
.chart-box { width: 100%; height: 249px; margin-top: 8px; overflow: hidden; }
.chart-empty { padding: 17px 0 10px; color: var(--color-text-secondary); }
.overview-message { display: flex; align-items: center; justify-content: space-between; gap: 14px; }
.overview-message p { margin-top: 4px; color: var(--color-text-secondary); }
.empty-guide { justify-content: flex-start; }

@media (max-width: 1160px) {
  .hero-break { display: none; }
  .overview-grid { grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr); }
}
@media (max-width: 960px) and (min-width: 776px), (max-width: 650px) {
  .training-hero, .overview-grid { grid-template-columns: minmax(0, 1fr); }
  .training-hero::before { inset: 44% 0 0; }
}
@media (max-width: 560px) {
  .training-hero { padding: 22px; gap: 19px; border-radius: 17px; }
  .stats-row { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; }
  .stat-card { padding: 11px 12px; }
  .recent-list li { grid-template-columns: minmax(0, 1fr) auto auto auto; gap: 7px; font-size: 13px; }
  .recent-list .recent-icon { display: none; }
}
</style>
