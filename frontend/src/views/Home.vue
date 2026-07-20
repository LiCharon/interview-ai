<template>
  <div class="home-page">
    <NavBar />
    <div class="page-container" v-loading="loading">
      <div class="page-header">
        <h1>面试仪表盘</h1>
        <p>追踪你的面试成长轨迹，发现薄弱环节，持续提升</p>
      </div>

      <!-- 统计卡片 -->
      <div class="stats-row">
        <div class="stat-card">
          <div class="stat-icon" style="background:#e8f4fd"><el-icon :size="28" color="#409eff"><TrendCharts /></el-icon></div>
          <div class="stat-body">
            <div class="stat-value">{{ data.totalInterviews || 0 }}</div>
            <div class="stat-label">总面试次数</div>
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-icon" style="background:#e8f8e8"><el-icon :size="28" color="#67c23a"><Medal /></el-icon></div>
          <div class="stat-body">
            <div class="stat-value" :class="scoreClass(data.avgScore)">{{ data.avgScore ?? '-' }}</div>
            <div class="stat-label">平均得分</div>
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-icon" style="background:#fdf6ec"><el-icon :size="28" color="#e6a23c"><CircleCheck /></el-icon></div>
          <div class="stat-body">
            <div class="stat-value">{{ data.completedCount || 0 }}</div>
            <div class="stat-label">已完成</div>
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-icon" style="background:#fde8ec"><el-icon :size="28" color="#f56c6c"><Clock /></el-icon></div>
          <div class="stat-body">
            <div class="stat-value">{{ data.inProgressCount || 0 }}</div>
            <div class="stat-label">进行中</div>
          </div>
        </div>
      </div>

      <!-- 图表行 -->
      <div class="charts-row" v-if="hasData">
        <div class="card chart-card">
          <h3>近6月趋势</h3>
          <div ref="trendChartRef" class="chart-box"></div>
          <div v-if="!data.trend?.length" class="chart-empty">暂无足够数据</div>
        </div>
        <div class="card chart-card">
          <h3>分数分布</h3>
          <div ref="pieChartRef" class="chart-box"></div>
          <div v-if="!hasScoreDist" class="chart-empty">暂无已完成面试</div>
        </div>
      </div>

      <!-- 薄弱点 + 最近面试 -->
      <div class="bottom-row" v-if="hasData">
        <div class="card">
          <h3>高频薄弱点 Top 5</h3>
          <div v-if="data.weakTopics?.length" class="weak-list">
            <div v-for="(wt, i) in data.weakTopics" :key="i" class="weak-item">
              <span class="weak-rank">#{{ i + 1 }}</span>
              <span class="weak-topic">{{ wt.topic }}</span>
              <el-tag size="small" type="warning">{{ wt.count }}次</el-tag>
            </div>
          </div>
          <div v-else class="chart-empty">暂无薄弱点数据，多参加几次面试后会出现</div>
        </div>
        <div class="card">
          <h3>最近面试</h3>
          <el-table :data="data.recentInterviews || []" stripe size="small" v-if="data.recentInterviews?.length">
            <el-table-column prop="position" label="岗位" show-overflow-tooltip />
            <el-table-column prop="company" label="公司" width="100">
              <template #default="{ row }">{{ row.company || '-' }}</template>
            </el-table-column>
            <el-table-column prop="totalScore" label="得分" width="70" align="center">
              <template #default="{ row }">
                <span :class="scoreClass(row.totalScore)">{{ row.totalScore ?? '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.status === 'COMPLETED'" type="success" size="small">已完成</el-tag>
                <el-tag v-else type="warning" size="small">进行中</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="center">
              <template #default="{ row }">
                <el-button size="small" type="primary" text
                           @click="$router.push(row.status === 'COMPLETED'
                             ? '/interview/' + row.id + '/report'
                             : '/interview/' + row.id)">
                  {{ row.status === 'COMPLETED' ? '报告' : '继续' }}
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-else class="chart-empty">暂无面试记录</div>
        </div>
      </div>

      <!-- 空态引导 -->
      <div class="empty-guide" v-if="!loading && !hasData">
        <el-result icon="info" title="暂无面试数据" sub-title="开始你的第一次模拟面试吧">
          <template #extra>
            <el-button type="primary" size="large" @click="$router.push('/interview/create')">
              开始模拟面试
            </el-button>
          </template>
        </el-result>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import NavBar from '../components/NavBar.vue'
import { getDashboard } from '../api/dashboard'

const loading = ref(true)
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

onMounted(async () => {
  try {
    const res = await getDashboard()
    Object.assign(data, res.data)
    await nextTick()
    if (hasData.value) {
      renderTrendChart()
      if (hasScoreDist.value) renderPieChart()
    }
  } catch { /* ignore */ } finally {
    loading.value = false
  }
})

function renderTrendChart() {
  if (!trendChartRef.value || !data.trend?.length) return
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendChartRef.value)
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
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
      lineStyle: { color: '#409eff', width: 3 },
      itemStyle: { color: '#409eff' },
      areaStyle: { color: 'rgba(64,158,255,0.1)' }
    }]
  })
}

function renderPieChart() {
  if (!pieChartRef.value) return
  if (pieChart) pieChart.dispose()
  const d = data.scoreDistribution
  pieChart = echarts.init(pieChartRef.value)
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c}次 ({d}%)' },
    legend: { bottom: 0, textStyle: { fontSize: 11 } },
    series: [{
      type: 'pie',
      radius: ['45%', '75%'],
      center: ['50%', '45%'],
      avoidLabelOverlap: false,
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold' } },
      data: [
        { value: d.excellent || 0, name: '优秀(>=85)', itemStyle: { color: '#67c23a' } },
        { value: d.good || 0, name: '良好(70-84)', itemStyle: { color: '#409eff' } },
        { value: d.average || 0, name: '一般(60-69)', itemStyle: { color: '#e6a23c' } },
        { value: d.poor || 0, name: '需加强(<60)', itemStyle: { color: '#f56c6c' } }
      ].filter(d => d.value > 0)
    }]
  })
}

window.addEventListener('resize', () => {
  trendChart?.resize()
  pieChart?.resize()
})

function scoreClass(s) {
  if (s == null) return ''
  if (s >= 80) return 'score-high'
  if (s >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.home-page { min-height: 100vh; background: var(--color-bg); }

.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}
.stat-card {
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 10px;
  padding: var(--space-lg);
  display: flex;
  align-items: center;
  gap: var(--space-md);
}
.stat-icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.stat-value { font-size: 26px; font-weight: 700; }
.stat-label { font-size: var(--text-xs); color: var(--color-text-secondary); margin-top: 2px; }

.charts-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}
.chart-card h3 { margin-bottom: var(--space-sm); }
.chart-box { width: 100%; height: 260px; }
.chart-empty {
  text-align: center;
  padding: 40px 20px;
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
}

.bottom-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}
.weak-list { margin-top: var(--space-sm); }
.weak-item {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: 8px 0;
  border-bottom: 1px solid var(--color-border);
}
.weak-item:last-child { border-bottom: none; }
.weak-rank { font-weight: 700; color: var(--color-primary); width: 28px; }
.weak-topic { flex: 1; font-size: var(--text-sm); }

.empty-guide { padding: 60px 0; }

@media (max-width: 768px) {
  .stats-row { grid-template-columns: repeat(2, 1fr); }
  .charts-row, .bottom-row { grid-template-columns: 1fr; }
}
</style>
