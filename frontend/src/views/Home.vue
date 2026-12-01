<template>
  <div class="home-page">
    <NavBar />
    <main class="page-container workspace">
      <section class="training-hero" aria-labelledby="workspace-title">
        <div class="hero-copy">
          <p class="hero-label"><el-icon><Microphone /></el-icon> InterviewAI</p>
          <h1 id="workspace-title">面试训练工作台</h1>
          <p>选一个目标岗位，练习技术场景题。<br class="hero-break">答完看追问、评分和薄弱点，给下一场练习找方向。</p>
          <div class="hero-actions">
            <router-link class="start-link" to="/interview/create">
              <el-icon><VideoPlay /></el-icon> 开始模拟面试
            </router-link>
            <router-link class="history-link" to="/interview/history">查看面试历史</router-link>
          </div>
        </div>

        <figure class="scenario-preview">
          <figcaption><el-icon><ChatLineRound /></el-icon> 场景题评分示例</figcaption>
          <p class="scenario-question">同一个请求被重复触发，你会怎么定位和处理？</p>
          <dl class="role-focus">
            <div><dt><el-icon><Coin /></el-icon> Java 后端</dt><dd>异常处理 · 幂等</dd></div>
            <div><dt><el-icon><Monitor /></el-icon> Web 前端</dt><dd>状态时序 · 交互边界</dd></div>
            <div><dt><el-icon><MagicStick /></el-icon> AI 应用开发</dt><dd>验证依据 · 失败恢复</dd></div>
          </dl>
        </figure>
      </section>

      <section class="training-overview" aria-labelledby="overview-title" :aria-busy="loading" v-loading="loading">
        <header class="section-heading">
          <h2 id="overview-title">训练概览</h2>
        </header>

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
              <dd :class="scoreClass(data.avgScore)">{{ data.avgScore ?? '—' }}</dd>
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
            <div class="bottom-row">
              <section class="card recent-card">
                <header class="panel-heading">
                  <h3>最近面试</h3>
                  <router-link to="/interview/history">全部记录</router-link>
                </header>
                <ul v-if="data.recentInterviews?.length" class="recent-list">
                  <li v-for="row in data.recentInterviews" :key="row.id">
                    <div class="recent-role">
                      <strong>{{ row.position }}</strong>
                      <span v-if="row.company">{{ row.company }}</span>
                    </div>
                    <span class="recent-score" :class="scoreClass(row.avgScore)">
                      {{ row.avgScore == null ? '—' : row.avgScore + ' 分' }}
                    </span>
                    <el-tag :type="row.status === 'COMPLETED' ? 'success' : 'warning'" round>
                      {{ row.status === 'COMPLETED' ? '已完成' : '进行中' }}
                    </el-tag>
                    <router-link :to="row.status === 'COMPLETED'
                      ? '/interview/' + row.id + '/report'
                      : '/interview/' + row.id">
                      {{ row.status === 'COMPLETED' ? '查看报告' : '继续答题' }}
                    </router-link>
                  </li>
                </ul>
                <p v-else class="chart-empty">暂无面试记录</p>
              </section>
              <section class="card">
                <h3>高频薄弱点</h3>
                <ol v-if="data.weakTopics?.length" class="weak-list">
                  <li v-for="wt in data.weakTopics" :key="wt.topic">
                    <span>{{ wt.topic }}</span>
                    <el-tag size="small" type="warning" round>{{ wt.count }} 次</el-tag>
                  </li>
                </ol>
                <p v-else class="chart-empty">暂无薄弱点记录</p>
              </section>
            </div>

            <div class="charts-row">
              <section class="card">
                <h3>近 6 个月得分趋势</h3>
                <div v-if="data.trend?.length" ref="trendChartRef" class="chart-box" role="img" aria-label="近六个月平均得分折线图"></div>
                <p v-else class="chart-empty">暂无足够数据</p>
              </section>
              <section class="card">
                <h3>分数分布</h3>
                <div v-if="hasScoreDist" ref="pieChartRef" class="chart-box" role="img" aria-label="已完成面试分数分布环形图"></div>
                <p v-else class="chart-empty">暂无已完成面试</p>
              </section>
            </div>
          </template>

          <div v-else-if="!loading" class="card overview-message empty-guide">
            <el-icon><Document /></el-icon>
            <div><h3>还没有面试记录</h3><p>完成第一场练习后，可在这里查看得分和薄弱点。</p></div>
          </div>
        </template>
      </section>
    </main>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import NavBar from '../components/NavBar.vue'
import { getDashboard } from '../api/dashboard'

const loading = ref(true)
const loadFailed = ref(false)
const data = reactive({
  totalInterviews: 0,
  avgScore: null,
  completedCount: 0,
  inProgressCount: 0,
  scoreDistribution: {},
  trend: [],
  weakTopics: [],
  recentInterviews: []
})

const hasData = computed(() => data.totalInterviews > 0)
const hasScoreDist = computed(() => {
  const d = data.scoreDistribution
  return d && (d.excellent || d.good || d.average || d.poor)
})

const trendChartRef = ref(null)
const pieChartRef = ref(null)
let trendChart = null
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
      renderTrendChart()
      if (hasScoreDist.value) renderPieChart()
      resizeObserver = new ResizeObserver(() => {
        trendChart?.resize()
        pieChart?.resize()
      })
      if (trendChartRef.value) resizeObserver.observe(trendChartRef.value)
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
  trendChart?.dispose()
  pieChart?.dispose()
})

function renderTrendChart() {
  if (!trendChartRef.value || !data.trend?.length) return
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendChartRef.value)
  trendChart.setOption({
    animation: false,
    tooltip: { trigger: 'axis', confine: true },
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: {
      type: 'category',
      data: data.trend.map(t => t.date),
      axisLabel: { fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      min: 0, max: 100,
      axisLabel: { fontSize: 11, formatter: '{value}分' }
    },
    series: [{
      name: '平均分',
      type: 'line',
      data: data.trend.map(t => t.avgScore),
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { color: '#3b52c4', width: 3 },
      itemStyle: { color: '#3b52c4' },
      areaStyle: { color: 'rgba(59,82,196,0.10)' }
    }]
  })
}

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
      radius: ['45%', '75%'],
      center: ['50%', '45%'],
      avoidLabelOverlap: false,
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold' } },
      data: [
        { value: d.excellent || 0, name: '优秀(>=85)', itemStyle: { color: '#20856e' } },
        { value: d.good || 0, name: '良好(70-84)', itemStyle: { color: '#3b52c4' } },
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
.workspace {
  max-width: 1264px;
  padding: clamp(20px, 3vw, 40px) clamp(16px, 3.5vw, 44px) 56px;
}

.training-hero {
  position: relative;
  isolation: isolate;
  display: grid;
  grid-template-columns: 1.04fr 1fr;
  align-items: center;
  gap: clamp(26px, 5vw, 72px);
  overflow: hidden;
  padding: clamp(28px, 4.4vw, 64px);
  color: #f8faff;
  background: radial-gradient(ellipse at 95% 15%, #293b92 0%, #192556 52%, #172044 100%);
  border-radius: 24px;
}

.training-hero::before {
  position: absolute;
  z-index: -1;
  inset: 0 0 0 38%;
  background-image: linear-gradient(#b3c3ff15 1px, transparent 1px),
    linear-gradient(90deg, #b3c3ff15 1px, transparent 1px);
  background-size: 32px 32px;
  mask-image: linear-gradient(90deg, transparent, #000 60%);
  content: '';
}

.hero-copy { min-width: 0; }
.hero-label, .scenario-preview figcaption {
  display: flex;
  align-items: center;
  gap: 9px;
  font-weight: 650;
}

.hero-copy .hero-label {
  margin-bottom: 17px;
  color: #c6d1ff;
  font-size: 15px;
  letter-spacing: .045em;
}

.hero-label .el-icon {
  width: 30px;
  height: 30px;
  background: #ffffff16;
  border: 1px solid #ffffff22;
  border-radius: 9px;
}

.hero-copy h1 {
  margin-bottom: 14px;
  color: inherit;
  font-size: clamp(32px, 4vw, 54px);
  font-weight: 750;
  line-height: 1.16;
}

.hero-copy > p {
  color: #d3ddfa;
  font-size: 15px;
  line-height: 1.8;
}

.hero-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 26px;
}

.hero-actions a {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  padding: 10px 15px;
  border: 1px solid transparent;
  border-radius: 10px;
  font-weight: 650;
  text-decoration: none;
}

.start-link { background: #dce5ff; color: #23356c; }
.start-link:hover { background: #fff; }
.hero-actions .history-link { border-color: #acbcf96e; color: #f5f7ff; }
.history-link:hover { background: #ffffff1e; }
.hero-actions a:focus-visible { outline-color: #dce5ff; }

.scenario-preview {
  min-width: 0;
  padding: clamp(17px, 2.2vw, 27px);
  border: 1px solid #d7e1ff69;
  border-radius: 18px;
  background: #f8faff;
  color: #192645;
  box-shadow: 0 16px 42px #10173c50;
}

.scenario-preview figcaption {
  color: #4057a8;
  font-size: 13px;
}

.scenario-preview figcaption .el-icon { font-size: 17px; }
.scenario-question {
  margin: 10px 0 15px;
  font-size: clamp(16px, 1.55vw, 22px);
  font-weight: 700;
  line-height: 1.45;
}

.role-focus > div {
  display: grid;
  grid-template-columns: minmax(112px, .9fr) minmax(0, 1fr);
  align-items: center;
  gap: 8px;
  padding: 9px 0;
  border-top: 1px solid #e2e7f5;
  font-size: 13px;
}

.role-focus dt { display: flex; align-items: center; gap: 7px; font-weight: 650; }
.role-focus dt .el-icon { color: #526ac2; flex: 0 0 auto; }
.role-focus dd { color: #4b5b7b; }

.training-overview { margin-top: 28px; }
.section-heading { margin-bottom: 12px; }
.section-heading h2 { font-size: 22px; }
.stats-row, .charts-row, .bottom-row { display: grid; gap: 16px; margin-bottom: 16px; }
.stats-row { grid-template-columns: repeat(4, minmax(0, 1fr)); }

.stat-card {
  min-width: 0;
  padding: 15px 18px 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: var(--color-surface);
}

.stat-card dt { display: flex; align-items: center; gap: 8px; color: var(--color-text-secondary); }
.stat-card dt .el-icon { color: var(--color-primary); font-size: 16px; }
.stat-card dd { margin-top: 7px; font-size: 29px; font-weight: 720; font-variant-numeric: tabular-nums; }

.bottom-row { grid-template-columns: minmax(0, 1.8fr) minmax(0, 1fr); }
.charts-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.workspace .card { min-width: 0; margin-bottom: 0; }
.workspace .card h3 { font-size: 16px; }
.panel-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.panel-heading a, .recent-list a { color: var(--color-primary); font-weight: 650; text-decoration: none; }
.panel-heading a:hover, .recent-list a:hover { text-decoration: underline; }
.recent-list, .weak-list { margin-top: 12px; list-style: none; }

.recent-list li, .weak-list li {
  display: grid;
  align-items: center;
  gap: 12px;
  padding: 12px 0;
  border-top: 1px solid var(--color-border);
}

.recent-list li { grid-template-columns: minmax(0, 1fr) auto auto auto; }
.recent-role { display: grid; gap: 3px; overflow-wrap: anywhere; }
.recent-role span { color: var(--color-text-secondary); font-size: 13px; }
.recent-score { white-space: nowrap; font-variant-numeric: tabular-nums; }
.weak-list li { grid-template-columns: minmax(0, 1fr) auto; overflow-wrap: anywhere; }
.workspace :deep(.el-tag--success) { --el-tag-text-color: #17715c; }
.workspace :deep(.el-tag--warning) { --el-tag-text-color: #8b571d; }
.chart-box { width: 100%; height: 249px; margin-top: 8px; overflow: hidden; }
.chart-empty { padding: 22px 0 10px; color: var(--color-text-secondary); }

.overview-message { display: flex; align-items: center; justify-content: space-between; gap: 14px; }
.overview-message p { margin-top: 5px; color: var(--color-text-secondary); line-height: 1.55; }
.empty-guide { justify-content: flex-start; }
.empty-guide > .el-icon {
  flex: 0 0 44px;
  height: 44px;
  border-radius: 12px;
  background: var(--color-primary-light);
  color: var(--color-primary);
  font-size: 21px;
}

@media (max-width: 860px) {
  .hero-break { display: none; }
  .bottom-row { grid-template-columns: minmax(0, 1fr); }
}

@media (max-width: 680px) {
  .training-hero, .charts-row { grid-template-columns: minmax(0, 1fr); }
  .training-hero { padding: 23px; border-radius: 18px; }
  .hero-copy .hero-label { margin-bottom: 12px; }
  .hero-actions { margin-top: 18px; }
  .stats-row { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
  .stat-card { padding: 12px 14px; }
}

@media (max-width: 440px) {
  .workspace .card { padding: 16px; }
  .recent-list li { column-gap: 8px; font-size: 13px; }
  .role-focus > div { grid-template-columns: minmax(104px, 1fr) minmax(0, 1fr); }
}

@media (max-width: 340px) {
  .recent-role { grid-column: 1 / -1; }
}
</style>
