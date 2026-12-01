<template>
  <main class="page-container knowledge-page">
    <header class="page-header">
      <div>
        <h1>个人知识库</h1>
        <p>把面试笔记和简历素材放在一起，随时回查。</p>
      </div>
      <el-button type="primary" size="large" :icon="Plus" @click="$router.push('/knowledge/create')">新建笔记</el-button>
    </header>

    <section class="card knowledge-search" aria-labelledby="knowledge-search-title">
      <div class="search-heading">
        <span class="search-icon"><el-icon><MagicStick /></el-icon></span>
        <div>
          <h2 id="knowledge-search-title">在你的笔记里找答案</h2>
          <p>用一句话提问，AI 会给出答案和参考笔记。</p>
        </div>
      </div>
      <form class="search-area" @submit.prevent="handleRagSearch">
        <el-input v-model="searchKeyword" aria-label="搜索笔记" placeholder="例如，接口如何限流？"
                  :prefix-icon="Search" clearable @clear="resetSearch" />
        <el-button type="primary" native-type="submit" :loading="searching">AI 语义搜索</el-button>
      </form>
    </section>

    <template v-if="searchMode">
      <div v-if="searching" class="card search-loading" role="status">
        <el-icon class="is-loading" :size="24"><Loading /></el-icon>
        <p>AI 正在查找相关笔记并生成回答…</p>
      </div>
      <template v-else>
        <section v-if="aiAnswer" class="card ai-answer-card">
          <h2><el-icon><MagicStick /></el-icon> AI 回答</h2>
          <div class="ai-content" v-html="renderedAiAnswer"></div>
        </section>
        <div v-if="!aiAnswer && !searchResults.length" class="card">
          <el-empty description="没有找到相关笔记，试试换个说法" />
        </div>
        <section v-if="searchResults.length" class="card sources-section">
          <h2>参考笔记 <span>（{{ searchResults.length }}）</span></h2>
          <ul class="source-list">
            <li v-for="row in searchResults" :key="row.id">
              <router-link :to="`/knowledge/${row.id}`">
                <div>
                  <strong>{{ row.title }}</strong>
                  <span>{{ [row.categoryName, row.updatedAt?.substring(0, 10)].filter(Boolean).join(' · ') }}</span>
                </div>
                <span class="source-score" :style="{ color: scoreColor(row.similarityScore) }">
                  相关度 {{ Math.round((row.similarityScore || 0) * 100) }}%
                </span>
              </router-link>
            </li>
          </ul>
        </section>
      </template>
    </template>

    <section v-else aria-labelledby="note-list-title">
      <div class="note-list-header">
        <h2 id="note-list-title">我的笔记 <span>{{ listTotal }} 篇</span></h2>
        <el-radio-group v-model="filterCategory" aria-label="笔记分类" @change="handleCategoryChange">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="INTERVIEW_NOTE">面试笔记</el-radio-button>
          <el-radio-button value="RESUME_MATERIAL">简历素材</el-radio-button>
        </el-radio-group>
      </div>

      <div v-if="listLoading" class="card"><el-skeleton :rows="4" animated /></div>
      <div v-else-if="list.length" class="note-grid">
        <article v-for="row in list" :key="row.id" class="card note-card">
          <div class="note-card-top">
            <span class="note-icon" :class="{ 'is-resume': row.category === 'RESUME_MATERIAL' }" aria-hidden="true">
              <el-icon><Document /></el-icon>
            </span>
            <el-tag size="small" :type="row.category === 'RESUME_MATERIAL' ? 'success' : 'primary'">{{ row.categoryName }}</el-tag>
          </div>
          <h3><router-link :to="`/knowledge/${row.id}`">{{ row.title }}</router-link></h3>
          <div v-if="row.tags" class="note-keywords">
            <span v-for="tag in row.tags.split(',').slice(0, 3)" :key="tag">{{ tag }}</span>
          </div>
          <div class="note-card-footer">
            <span class="note-visibility"><el-icon><View v-if="row.isPublic === 1" /><Lock v-else /></el-icon>{{ row.isPublic === 1 ? '公开' : '私有' }}</span>
            <span>{{ row.viewCount || 0 }} 次浏览</span>
            <span>{{ row.updatedAt?.substring(0, 10) }}</span>
            <el-button link type="danger" size="small" class="note-delete" @click="handleDelete(row)">删除</el-button>
          </div>
        </article>
      </div>
      <div v-else class="card">
        <el-empty :description="filterCategory ? '这个分类还没有笔记' : '还没有笔记'">
          <el-button type="primary" :icon="Plus" @click="$router.push('/knowledge/create')">新建笔记</el-button>
        </el-empty>
      </div>
      <div v-if="listTotal > listSize" class="pagination-wrap">
        <el-pagination background layout="prev, pager, next" :total="listTotal" :pager-count="5"
                       :page-size="listSize" :current-page="listPage" @current-change="handlePageChange" />
      </div>
    </section>
  </main>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { renderMarkdown } from '../utils/markdown'
import { getKnowledgeList, ragSearchWithAi, deleteKnowledge } from '../api/knowledge'

// ————— 列表 —————
const list = ref([])
const listLoading = ref(true)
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

const renderedAiAnswer = computed(() => {
  return renderMarkdown(aiAnswer.value)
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
  if (score > 0.8) return 'var(--score-high)'
  if (score > 0.6) return 'var(--color-primary)'
  return 'var(--score-mid)'
}

// ————— 操作 —————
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
.page-header, .note-list-header { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 14px; }
.knowledge-search { display: grid; gap: 16px; margin-bottom: var(--space-xl); background: var(--color-primary-light); }
.search-heading { display: flex; align-items: center; gap: 12px; }
.search-heading h2, .note-list-header h2, .sources-section h2 { font-size: 16px; }
.search-heading p { margin-top: 3px; color: var(--color-text-secondary); font-size: 13px; }
.search-icon, .note-icon {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: var(--color-primary-light);
  color: var(--color-primary);
  font-size: 18px;
}
.search-icon { background: var(--color-surface); }
.search-area { display: flex; align-items: stretch; gap: 8px; }
.search-area .el-input { min-width: 0; }
.search-loading { padding: var(--space-xl); text-align: center; color: var(--color-text-secondary); }
.search-loading .el-icon { margin-bottom: 7px; color: var(--color-primary); }
.ai-answer-card h2 { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; color: var(--color-primary); font-size: 16px; }
.ai-answer-card .ai-content { white-space: normal; }
.source-list { margin-top: 10px; list-style: none; }
.source-list a { display: flex; align-items: center; justify-content: space-between; gap: 10px; border-top: 1px solid var(--color-border); padding-block: 11px; color: var(--color-text); text-decoration: none; }
.source-list a:hover strong { color: var(--color-primary); }
.source-list strong { overflow-wrap: anywhere; }
.source-list a div > span { display: block; margin-top: 3px; color: var(--color-text-secondary); font-size: 12px; }
.source-score { flex: 0 0 auto; font-size: 12px; font-weight: 650; }
.note-list-header { margin-bottom: 14px; }
.note-list-header h2 span, .sources-section h2 span { margin-left: 4px; color: var(--color-text-secondary); font-size: 12px; font-weight: 500; }
.note-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 290px), 1fr)); gap: var(--space-md); }
.note-card { display: flex; flex-direction: column; margin-bottom: 0; transition: border-color .16s ease; }
.note-card:focus-within, .note-card:hover { border-color: var(--color-primary); }
.note-card-top, .note-card-footer, .note-keywords { display: flex; align-items: center; flex-wrap: wrap; gap: 7px; }
.note-card-top { justify-content: space-between; }
.note-icon.is-resume { background: #e5f6ed; color: #22775c; }
.note-card h3 { margin-block: 12px 8px; font-size: 16px; overflow-wrap: anywhere; }
.note-card h3 a { color: inherit; text-decoration: none; }
.note-card h3 a:hover { color: var(--color-primary); }
.note-keywords { margin-bottom: 9px; font-size: 12px; color: var(--color-text-secondary); }
.note-keywords span { padding: 3px 6px; border-radius: 5px; background: var(--color-bg); overflow-wrap: anywhere; }
.note-card-footer { margin-top: auto; border-top: 1px solid var(--color-border); padding-top: 10px; color: var(--color-text-secondary); font-size: 12px; }
.note-visibility { display: inline-flex; align-items: center; gap: 3px; }
.note-delete { margin-left: auto; }
.pagination-wrap { display: flex; justify-content: center; margin-top: var(--space-lg); }

@media (prefers-reduced-motion: reduce) {
  .note-card { transition: none; }
}
</style>
