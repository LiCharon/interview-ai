<template>
  <div class="knowledge-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <div class="header-left">
          <h1>个人知识库</h1>
          <p>整理面试笔记和简历素材，AI 帮你打标签、写摘要、做语义搜索</p>
        </div>
        <el-button type="primary" size="large" @click="$router.push('/knowledge/create')">
          <el-icon><Plus /></el-icon>新建笔记
        </el-button>
      </div>

      <!-- 分类筛选 + RAG 搜索 -->
      <div class="toolbar">
        <div class="category-tabs">
          <el-radio-group v-model="filterCategory" @change="handleCategoryChange">
            <el-radio-button value="">全部</el-radio-button>
            <el-radio-button value="INTERVIEW_NOTE">面试笔记</el-radio-button>
            <el-radio-button value="RESUME_MATERIAL">简历素材</el-radio-button>
          </el-radio-group>
        </div>
        <div class="search-area">
          <el-input v-model="searchKeyword" placeholder="AI 混合搜索 — BM25 + 向量 + AI 精排，用自然语言搜笔记" clearable
                    @keyup.enter="handleRagSearch" @clear="resetSearch">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" :loading="searching" @click="handleRagSearch" style="margin-left:8px">
            AI 语义搜索
          </el-button>
        </div>
      </div>

      <!-- RAG 搜索结果：AI 回答 + 来源笔记 -->
      <div class="card" v-if="searchMode">
        <div v-if="searching" class="search-loading">
          <el-icon class="is-loading" :size="32"><Loading /></el-icon>
          <p>AI 正在阅读理解你的笔记并生成回答...</p>
          <p style="font-size:12px;color:var(--color-text-secondary);margin-top:4px">检索 → Reranker 精排 → LLM 阅读理解</p>
        </div>
        <template v-else>
          <!-- AI 回答 -->
          <div v-if="aiAnswer" class="ai-answer-card">
            <div class="ai-answer-header">
              <span class="ai-badge">🤖 AI 回答</span>
              <span class="ai-hint">基于你的笔记内容生成</span>
            </div>
            <div class="ai-answer-body" v-html="renderedAiAnswer"></div>
          </div>
          <el-empty v-if="!aiAnswer && !searchResults.length" description="没有找到相关笔记，试试换个说法" />

          <!-- 来源笔记 -->
          <div v-if="searchResults.length" class="sources-section">
            <h4>📄 参考笔记（{{ searchResults.length }} 篇）</h4>
            <el-table :data="searchResults" stripe @row-click="handleRowClick" style="cursor:pointer">
              <el-table-column label="标题" show-overflow-tooltip>
                <template #default="{ row }">
                  <span>{{ row.title }}</span>
                  <el-tag size="small" style="margin-left:8px">{{ row.categoryName }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="相关度" width="120" align="center">
                <template #default="{ row }">
                  <el-progress :percentage="Math.round((row.similarityScore || 0) * 100)"
                               :color="scoreColor(row.similarityScore)" :stroke-width="8" />
                </template>
              </el-table-column>
              <el-table-column prop="updatedAt" label="更新时间" width="120" align="center">
                <template #default="{ row }">{{ row.updatedAt?.substring(0, 10) }}</template>
              </el-table-column>
            </el-table>
          </div>
        </template>
      </div>

      <!-- 默认视图：笔记列表 -->
      <div class="card" v-if="!searchMode">
        <h3>{{ filterCategory ? (filterCategory === 'INTERVIEW_NOTE' ? '面试笔记' : '简历素材') : '全部笔记' }}</h3>
        <el-table v-if="list.length" :data="list" stripe @row-click="handleRowClick" style="cursor:pointer"
                  v-loading="listLoading">
          <el-table-column prop="title" label="标题" show-overflow-tooltip />
          <el-table-column label="分类" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="row.category === 'RESUME_MATERIAL' ? 'success' : ''" size="small">
                {{ row.categoryName }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="tags" label="标签" width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <template v-if="row.tags">
                <el-tag v-for="t in row.tags.split(',').slice(0,3)" :key="t" size="small" style="margin-right:4px">{{ t }}</el-tag>
              </template>
              <span v-else style="color:var(--color-text-secondary)">—</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-icon v-if="row.isPublic === 1" style="color:var(--color-success)"><View /></el-icon>
              <el-icon v-else style="color:var(--color-text-secondary)"><Lock /></el-icon>
            </template>
          </el-table-column>
          <el-table-column prop="viewCount" label="浏览" width="70" align="center" />
          <el-table-column prop="updatedAt" label="更新时间" width="120" align="center">
            <template #default="{ row }">{{ row.updatedAt?.substring(0, 10) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="danger" size="small" @click.stop="handleDelete(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else-if="!listLoading" description="还没有笔记，点击右上角「新建笔记」开始写吧" />
        <div class="pagination-wrap" v-if="listTotal > listSize">
          <el-pagination background layout="prev, pager, next" :total="listTotal"
                         :page-size="listSize" :current-page="listPage" @current-change="handlePageChange" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { getKnowledgeList, ragSearchWithAi, deleteKnowledge } from '../api/knowledge'

const router = useRouter()

// ————— 列表 —————
const list = ref([])
const listLoading = ref(false)
const listPage = ref(1)
const listSize = ref(10)
const listTotal = ref(0)
const filterCategory = ref('')

async function loadList() {
  listLoading.value = true
  try {
    const res = await getKnowledgeList({
      category: filterCategory.value || undefined,
      page: listPage.value,
      size: listSize.value
    })
    list.value = res.data.records || []
    listTotal.value = res.data.total || 0
  } finally {
    listLoading.value = false
  }
}

function handleCategoryChange() {
  listPage.value = 1
  loadList()
}

function handlePageChange(page) {
  listPage.value = page
  loadList()
}

// ————— RAG 搜索（AI 阅读理解笔记内容后回答） —————
const searchKeyword = ref('')
const searching = ref(false)
const searchMode = ref(false)
const searchResults = ref([])
const aiAnswer = ref('')

// 简单 Markdown → HTML 渲染
function renderMarkdown(text) {
  if (!text) return ''
  return text
    .replace(/### (.+)/g, '<h4>$1</h4>')
    .replace(/## (.+)/g, '<h3>$1</h3>')
    .replace(/# (.+)/g, '<h2>$1</h2>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\*(.+?)\*/g, '<em>$1</em>')
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/^- (.+)/gm, '<li>$1</li>')
    .replace(/(<li>.*<\/li>)/gs, '<ul>$1</ul>')
    .replace(/\n\n/g, '</p><p>')
    .replace(/\n/g, '<br>')
}

const renderedAiAnswer = computed(() => {
  return '<p>' + renderMarkdown(aiAnswer.value) + '</p>'
})

async function handleRagSearch() {
  if (!searchKeyword.value.trim()) return
  searching.value = true
  searchResults.value = []
  aiAnswer.value = ''
  searchMode.value = true
  try {
    const res = await ragSearchWithAi(searchKeyword.value, 10)
    searchResults.value = res.data?.results || []
    aiAnswer.value = res.data?.aiAnswer || ''
    if (searchResults.value.length === 0 && !aiAnswer.value) {
      ElMessage.info('没有找到相关笔记，试试换个说法或先创建一些笔记')
    }
  } catch {
    ElMessage.error('AI 搜索失败，请稍后重试')
  } finally {
    searching.value = false
  }
}

function resetSearch() {
  searchKeyword.value = ''
  searchMode.value = false
  searchResults.value = []
  aiAnswer.value = ''
}

function scoreColor(score) {
  if (!score) return '#c0c4cc'
  if (score > 0.8) return '#67c23a'
  if (score > 0.6) return '#409eff'
  return '#e6a23c'
}

// ————— 操作 —————
function handleRowClick(row) {
  router.push(`/knowledge/${row.id}`)
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.title}」吗？删除后不可恢复。`, '确认删除', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return // 取消
  }
  try {
    await deleteKnowledge(row.id)
    ElMessage.success('笔记已删除')
    loadList()
  } catch {
    ElMessage.error('删除失败')
  }
}

// ————— 初始化 —————
onMounted(() => {
  loadList()
})
</script>

<style scoped>
.knowledge-page { min-height: 100vh; background: var(--color-bg); }

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}
.header-left h1 { margin: 0; }
.header-left p { margin: 4px 0 0; color: var(--color-text-secondary); font-size: var(--text-sm); }

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}

.search-area {
  display: flex;
  width: 440px;
}

.search-loading {
  text-align: center;
  padding: var(--space-xl);
  color: var(--color-text-secondary);
}

/* AI 回答卡片 */
.ai-answer-card {
  background: linear-gradient(135deg, #f0f7ff 0%, #f5f0ff 100%);
  border: 1px solid #d4c5f0;
  border-radius: 12px;
  padding: var(--space-lg);
  margin-bottom: var(--space-lg);
}
.ai-answer-header {
  display: flex;
  align-items: center;
  gap: var(--space-md);
  margin-bottom: var(--space-md);
  padding-bottom: var(--space-sm);
  border-bottom: 1px solid #e8e0f0;
}
.ai-badge {
  background: linear-gradient(135deg, #6c5ce7, #a29bfe);
  color: #fff;
  padding: 2px 12px;
  border-radius: 20px;
  font-size: 13px;
  font-weight: 600;
}
.ai-hint {
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
}
.ai-answer-body {
  line-height: 1.8;
  color: var(--color-text-primary);
  font-size: var(--text-base);
}
.ai-answer-body :deep(h2) { font-size: 18px; margin: 16px 0 8px; }
.ai-answer-body :deep(h3) { font-size: 16px; margin: 12px 0 6px; }
.ai-answer-body :deep(h4) { font-size: 15px; margin: 10px 0 4px; }
.ai-answer-body :deep(strong) { color: #5b3cc4; }
.ai-answer-body :deep(code) {
  background: #f0edf6;
  padding: 1px 6px;
  border-radius: 4px;
  font-size: 13px;
}
.ai-answer-body :deep(li) { margin-left: 20px; }
.ai-answer-body :deep(p) { margin-bottom: 8px; }
.ai-answer-body :deep(ul) { margin: 8px 0; }

/* 来源笔记区域 */
.sources-section { margin-top: var(--space-lg); }
.sources-section h4 {
  margin: 0 0 var(--space-md);
  font-size: var(--text-base);
  color: var(--color-text-secondary);
}

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: var(--space-md);
}
</style>
