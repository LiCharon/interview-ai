<template>
  <div class="exp-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <h1>面经知识库</h1>
        <p>搜索真实面经，AI 帮你提炼高频题和面试风格</p>
      </div>

      <!-- 搜索栏 -->
      <div class="search-bar">
        <el-input v-model="keyword" size="large" placeholder="搜索面经，如「字节跳动 Java 实习」"
                  clearable @keyup.enter="handleSearch">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" size="large" :loading="searching" @click="handleSearch"
                   style="margin-left:12px">AI 搜索</el-button>
      </div>

      <!-- AI 总结 -->
      <div class="card" v-if="aiSummary">
        <h3>AI 总结</h3>
        <div class="ai-content" v-html="aiSummaryHtml"></div>
      </div>

      <!-- 面经列表 -->
      <div class="card" v-if="experiences.length">
        <el-table :data="experiences" stripe @row-click="handleRowClick" style="cursor:pointer">
          <el-table-column prop="company" label="公司" width="120" />
          <el-table-column prop="position" label="岗位" width="140" />
          <el-table-column prop="title" label="标题" show-overflow-tooltip />
          <el-table-column prop="viewCount" label="浏览" width="80" align="center" />
          <el-table-column prop="createdAt" label="时间" width="110">
            <template #default="{ row }">{{ row.createdAt?.substring(0, 10) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <el-empty v-if="!experiences.length && !searching" description="暂无面经，试试搜索关键词" />

      <!-- 面经详情弹窗 -->
      <el-dialog v-model="showDetail" :title="detail.title" width="700px">
        <div class="ai-content" v-html="detailContent"></div>
        <div style="margin-top:12px;color:var(--color-text-secondary);font-size:var(--text-xs)">
          {{ detail.company }} · {{ detail.position }} · 浏览 {{ detail.viewCount }}
        </div>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import NavBar from '../components/NavBar.vue'
import { getExperienceList, searchExperience, getExperienceDetail } from '../api/experience'

const keyword = ref('')
const searching = ref(false)
const experiences = ref([])
const aiSummary = ref('')
const showDetail = ref(false)
const detail = ref({})

const aiSummaryHtml = computed(() => {
  if (!aiSummary.value) return ''
  return aiSummary.value
    .replace(/## (.+)/g, '<h2>$1</h2>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/- (.+)/g, '<li>$1</li>')
    .replace(/\n\n/g, '</p><p>')
    .replace(/\n/g, '<br>')
})

const detailContent = computed(() => {
  if (!detail.value.content) return ''
  return detail.value.content
    .replace(/## (.+)/g, '<h2>$1</h2>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/- (.+)/g, '<li>$1</li>')
    .replace(/\n/g, '<br>')
})

async function handleSearch() {
  if (!keyword.value.trim()) return
  searching.value = true
  aiSummary.value = ''
  try {
    const res = await searchExperience(keyword.value)
    experiences.value = res.data.experiences || []
    aiSummary.value = res.data.aiSummary || ''
  } finally {
    searching.value = false
  }
}

async function handleRowClick(row) {
  try {
    const res = await getExperienceDetail(row.id)
    detail.value = res.data
    showDetail.value = true
  } catch { /* handled */ }
}
</script>

<style scoped>
.exp-page { min-height: 100vh; background: var(--color-bg); }
.search-bar { display: flex; margin-bottom: var(--space-lg); }
.search-bar .el-input { flex: 1; }
</style>
