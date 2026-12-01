<template>
  <section class="card" aria-labelledby="position-growth-title">
    <div class="growth-heading">
      <h3 id="position-growth-title">同岗位得分变化</h3>
      <el-select v-if="positions.length > 1" v-model="selectedKey" aria-label="选择要比较的岗位、模式和难度">
        <el-option v-for="group in positions" :key="groupKey(group)" :value="groupKey(group)" :label="groupLabel(group)" />
      </el-select>
    </div>
    <template v-if="activeGroup">
      <p v-if="positions.length === 1" class="growth-group">{{ groupLabel(activeGroup) }}</p>
      <p v-if="activeGroup.sampleCount < 2" class="growth-message">已有 {{ activeGroup.sampleCount }} 场可比较记录，完成至少 2 场后显示趋势。</p>
      <template v-else>
        <p class="growth-message">共 {{ activeGroup.sampleCount }} 场，展示最近 {{ activeGroup.points.length }} 场。</p>
        <div ref="chartElement" class="growth-chart" role="img" :aria-label="`${groupLabel(activeGroup)}平均分折线图`"></div>
        <details class="growth-details">
          <summary>查看每场平均分与报告</summary>
          <ul>
            <li v-for="point in activeGroup.points" :key="point.recordId">
              <router-link :to="{ name: 'InterviewReport', params: { id: point.recordId } }">
                {{ formatDate(point.finishedAt) }}　{{ point.avgScore }} 分
              </router-link>
            </li>
          </ul>
        </details>
      </template>
    </template>
    <p v-else class="growth-message">完成一场有评分的岗位练习后，这里会显示样本数。</p>
    <p class="growth-criteria">同岗位、同模式、同难度，且已结束并有评分的记录计入。题目、简历和 JD 的变化也可能影响分数。</p>
  </section>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  positions: { type: Array, default: () => [] }
})

const selectedKey = ref('')
const chartElement = ref(null)
const activeGroup = computed(() => props.positions.find(group => groupKey(group) === selectedKey.value)
  || props.positions[0])

watch(() => props.positions, (positions) => {
  if (!positions.some(group => groupKey(group) === selectedKey.value)) {
    selectedKey.value = positions.length ? groupKey(positions[0]) : ''
  }
}, { immediate: true })

function groupKey(group) {
  return `${group.positionCode}/${group.mode}/${group.difficulty}`
}

function groupLabel(group) {
  const modes = { PIPELINE: '预生成题', AGENT: 'Agent 对话' }
  const difficulties = { EASY: '简单', MEDIUM: '中等', HARD: '困难' }
  return `${group.position || group.positionCode} · ${modes[group.mode] || group.mode} · ${difficulties[group.difficulty] || group.difficulty}`
}

function formatDate(date) {
  return date?.slice(0, 16).replace('T', ' ') || ''
}

watch([chartElement, activeGroup], ([element, group], _previous, onCleanup) => {
  if (!element || !group || group.sampleCount < 2) return
  const chart = echarts.init(element)
  chart.setOption({
    animation: false,
    tooltip: { trigger: 'axis', confine: true },
    grid: { left: 44, right: 18, top: 16, bottom: 28 },
    xAxis: {
      type: 'category',
      data: group.points.map(point => formatDate(point.finishedAt)),
      axisLabel: { formatter: date => date.slice(5, 10), hideOverlap: true }
    },
    yAxis: { type: 'value', min: 0, max: 100, axisLabel: { formatter: '{value}分' } },
    series: [{ name: '平均分', type: 'line', data: group.points.map(point => point.avgScore), color: '#5344de' }]
  })

  const observer = new ResizeObserver(() => chart.resize())
  observer.observe(element)
  onCleanup(() => {
    observer.disconnect()
    chart.dispose()
  })
}, { flush: 'post' })
</script>

<style scoped>
.growth-heading { display: flex; flex-wrap: wrap; gap: var(--space-sm); align-items: center; justify-content: space-between; }
.growth-heading .el-select { width: min(100%, 340px); }
.growth-group { margin: var(--space-sm) 0 0; font-weight: 600; }
.growth-message, .growth-criteria { margin: var(--space-sm) 0 0; color: var(--color-text-secondary); }
.growth-criteria { font-size: var(--text-xs); }
.growth-chart { width: 100%; height: 182px; overflow: hidden; }
.growth-details summary { cursor: pointer; }
.growth-details ul { margin: var(--space-xs) 0; padding-inline-start: 1.25rem; }
.growth-details a { color: var(--color-primary); text-underline-offset: 3px; }
</style>
