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
          <el-input v-model="searchKeyword" placeholder="RAG 语义搜索 — 用自然语言搜笔记" clearable
                    @keyup.enter="handleRagSearch" @clear="resetSearch">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" :loading="searching" @click="handleRagSearch" style="margin-left:8px">
            AI 语义搜索
          </el-button>
        </div>
      </div>

      <!-- RAG 搜索结果 -->
      <div class="card" v-if="searchMode">
        <h3>语义搜索结果（{{ searchResults.length }} 条）</h3>
        <div v-if="searching" class="search-loading">
          <el-icon class="is-loading" :size="24"><Loading /></el-icon>
          <p>正在计算语义相似度...</p>
        </div>
        <template v-else>
          <el-table v-if="searchResults.length" :data="searchResults" stripe @row-click="handleRowClick" style="cursor:pointer">
            <el-table-column label="标题" show-overflow-tooltip>
              <template #default="{ row }">
                <span>{{ row.title }}</span>
                <el-tag size="small" style="margin-left:8px">{{ row.categoryName }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="语义相似度" width="140" align="center">
              <template #default="{ row }">
                <el-progress :percentage="Math.round((row.similarityScore || 0) * 100)"
                             :color="scoreColor(row.similarityScore)" :stroke-width="8" />
              </template>
            </el-table-column>
            <el-table-column prop="updatedAt" label="更新时间" width="120" align="center">
              <template #default="{ row }">{{ row.updatedAt?.substring(0, 10) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="没有找到语义相关的笔记，试试换个说法" />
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
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { getKnowledgeList, ragSearch, deleteKnowledge } from '../api/knowledge'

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

// ————— RAG 搜索 —————
const searchKeyword = ref('')
const searching = ref(false)
const searchMode = ref(false)
const searchResults = ref([])

async function handleRagSearch() {
  if (!searchKeyword.value.trim()) return
  searching.value = true
  searchResults.value = []
  searchMode.value = true
  try {
    const res = await ragSearch(searchKeyword.value, 10)
    searchResults.value = res.data || []
    if (searchResults.value.length === 0) {
      ElMessage.info('没有语义相关的笔记，试试换个说法或先创建一些笔记')
    }
  } catch {
    ElMessage.error('语义搜索失败，请稍后重试')
  } finally {
    searching.value = false
  }
}

function resetSearch() {
  searchKeyword.value = ''
  searchMode.value = false
  searchResults.value = []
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

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: var(--space-md);
}
</style>
