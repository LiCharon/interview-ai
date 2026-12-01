<template>
  <main class="page-container exp-page">
    <header class="page-header">
      <div>
        <h1>面经知识库</h1>
        <p>看看不同公司和岗位常问什么，也可以分享自己的面试经历。</p>
      </div>
      <el-button type="primary" size="large" @click="showCreate = true">
        <el-icon><Plus /></el-icon>贡献面经
      </el-button>
    </header>

    <section class="card exp-search" aria-labelledby="exp-search-title">
      <div class="search-heading">
        <span class="search-icon"><el-icon><Search /></el-icon></span>
        <div>
          <h2 id="exp-search-title">按公司或岗位查面经</h2>
          <p>AI 会从搜索结果中提炼高频题和面试风格。</p>
        </div>
      </div>
      <form class="search-bar" @submit.prevent="handleSearch">
        <el-input v-model="keyword" aria-label="搜索面经" placeholder="例如，字节跳动 Java 实习" clearable @clear="resetToDefault" />
        <el-button type="primary" native-type="submit" :loading="searching">AI 搜索</el-button>
      </form>
    </section>

    <section v-if="searchMode && aiSummary" class="card ai-summary">
      <h2><el-icon><MagicStick /></el-icon> AI 总结</h2>
      <div class="ai-content" v-html="aiSummaryHtml"></div>
    </section>

    <div v-if="searchMode && searching" class="card search-loading" role="status">
      <el-icon class="is-loading" :size="24"><Loading /></el-icon>
      <p>AI 正在分析面经，请稍候…</p>
    </div>

    <el-radio-group v-if="!searchMode" v-model="activeTab" class="exp-tabs"
                    aria-label="面经知识库分类" @change="handleTabChange">
      <el-radio-button value="experience">面经</el-radio-button>
      <el-radio-button value="notes">公共笔记</el-radio-button>
    </el-radio-group>

    <section v-if="!searchMode && activeTab === 'experience' && hotList.length" class="hot-section">
      <h2>热门面经</h2>
      <div class="hot-grid">
        <button v-for="item in hotList" :key="item.id" class="hot-card" type="button" @click="handleRowClick(item)">
          <span class="hot-card-top">
            <span class="hot-card-company">{{ item.company }}</span>
            <el-icon><ArrowRight /></el-icon>
          </span>
          <strong class="hot-card-title">{{ item.title }}</strong>
          <span class="hot-card-meta">
            <span>{{ item.position }}</span>
            <span>{{ item.viewCount || 0 }} 次浏览</span>
          </span>
        </button>
      </div>
    </section>

    <section v-if="(searchMode && !searching) || (!searchMode && activeTab === 'experience')" class="card results-card">
      <div class="list-toolbar">
        <h2>{{ searchMode ? '搜索结果' : '全部面经' }} <span>{{ searchMode ? experiences.length : listTotal }} 篇</span></h2>
        <el-select v-if="!searchMode" v-model="filterCompany" class="company-select"
                   aria-label="按公司筛选" placeholder="全部公司" clearable filterable @change="handleCompanyChange">
          <el-option v-for="company in companyOptions" :key="company" :label="company" :value="company" />
        </el-select>
      </div>
      <el-skeleton v-if="!searchMode && listLoading" :rows="4" animated />
      <ul v-else-if="(searchMode ? experiences : allList).length" class="result-list">
        <li v-for="item in (searchMode ? experiences : allList)" :key="item.id">
          <button type="button" class="result-row" @click="handleRowClick(item)">
            <span class="result-main">
              <strong>{{ item.title }}</strong>
              <span>{{ [item.company, item.position].filter(Boolean).join(' · ') }}</span>
            </span>
            <span class="result-meta">
              <el-tag v-if="!searchMode" size="small" :type="item.difficultyLevel === 'HARD' ? 'danger' : item.difficultyLevel === 'MEDIUM' ? 'warning' : 'success'">
                {{ item.difficultyLevel === 'HARD' ? '困难' : item.difficultyLevel === 'MEDIUM' ? '中等' : '简单' }}
              </el-tag>
              <span>{{ item.viewCount || 0 }} 次浏览</span>
              <span>{{ item.createdAt?.substring(0, 10) }}</span>
            </span>
            <el-icon class="result-arrow"><ArrowRight /></el-icon>
          </button>
        </li>
      </ul>
      <el-empty v-else :description="searchMode ? '未找到相关面经，换个关键词试试' : '暂无面经'" />
      <div v-if="!searchMode && listTotal > listSize" class="pagination-wrap">
        <el-pagination background layout="prev, pager, next" :total="listTotal" :pager-count="5"
                       :page-size="listSize" :current-page="listPage" @current-change="handlePageChange" />
      </div>
    </section>

    <section v-if="!searchMode && activeTab === 'notes'" class="card results-card">
      <div class="list-toolbar">
        <h2>社区公开笔记 <span>{{ notesTotal }} 篇</span></h2>
      </div>
      <el-skeleton v-if="notesLoading" :rows="4" animated />
      <ul v-else-if="publicNotes.length" class="result-list">
        <li v-for="item in publicNotes" :key="item.id">
          <button type="button" class="result-row" @click="handleNoteClick(item)">
            <span class="result-main">
              <strong>{{ item.title }}</strong>
              <span v-if="item.tags">{{ item.tags.split(',').slice(0, 3).join(' · ') }}</span>
            </span>
            <span class="result-meta">
              <el-tag size="small" :type="item.category === 'RESUME_MATERIAL' ? 'success' : 'primary'">{{ item.categoryName }}</el-tag>
              <span>{{ item.viewCount || 0 }} 次浏览</span>
              <span>{{ item.updatedAt?.substring(0, 10) }}</span>
            </span>
            <el-icon class="result-arrow"><ArrowRight /></el-icon>
          </button>
        </li>
      </ul>
      <el-empty v-else description="暂无公开笔记" />
      <div v-if="notesTotal > notesSize" class="pagination-wrap">
        <el-pagination background layout="prev, pager, next" :total="notesTotal" :pager-count="5"
                       :page-size="notesSize" :current-page="notesPage" @current-change="handleNotesPageChange" />
      </div>
    </section>

    <!-- 面经详情弹窗 -->
    <el-dialog v-model="showDetail" :title="detail.title" width="min(700px, calc(100vw - 32px))" top="8vh">
      <div class="ai-content" v-html="detailContent"></div>
      <div class="dialog-meta">
        {{ detail.company }} · {{ detail.position }} · 浏览 {{ detail.viewCount }}
      </div>
    </el-dialog>

    <!-- 录入面经弹窗 -->
    <el-dialog v-model="showCreate" title="贡献面经" width="min(650px, calc(100vw - 32px))" top="6vh" :close-on-click-modal="false">
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-position="top">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="公司" prop="company">
              <el-input v-model="createForm.company" placeholder="如：字节跳动" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="岗位" prop="position">
              <el-input v-model="createForm.position" placeholder="如：Java后端开发" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="实习类型" prop="jobType">
              <el-select v-model="createForm.jobType" style="width:100%">
                <el-option label="日常实习" value="DAILY_INTERN" />
                <el-option label="暑期实习" value="TRANSFER_INTERN" />
                <el-option label="秋招/春招" value="FULLTIME" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="难度" prop="difficultyLevel">
              <el-select v-model="createForm.difficultyLevel" style="width:100%">
                <el-option label="简单" value="EASY" />
                <el-option label="中等" value="MEDIUM" />
                <el-option label="困难" value="HARD" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="标题" prop="title">
          <el-input v-model="createForm.title" placeholder="如：字节跳动 Java 后端日常实习三面面经" />
        </el-form-item>
        <el-form-item label="正文" prop="content">
          <el-input v-model="createForm.content" type="textarea" :rows="10"
                    placeholder="支持 Markdown 格式，请尽可能详细描述面试过程..." />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="标签">
              <el-input v-model="createForm.tags" placeholder="用逗号分隔,如：Java,实习,字节" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="来源">
              <el-input v-model="createForm.source" placeholder="如：牛客网、知乎" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="handleCreate">提交面经</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { renderMarkdown } from '../utils/markdown'
import { ElMessage } from 'element-plus'
import { getExperienceList, getExperienceDetail, searchExperience, getHotExperiences, createExperience } from '../api/experience'
import { getPublicKnowledgeList, getPublicKnowledgeDetail } from '../api/knowledge'

// ————— 搜索 —————
const keyword = ref('')
const searching = ref(false)
const searchMode = ref(false)
const experiences = ref([])
const aiSummary = ref('')

const aiSummaryHtml = computed(() => {
  if (!aiSummary.value) return ''
  return renderMarkdown(aiSummary.value)
})

async function handleSearch() {
  if (!keyword.value.trim()) return
  searching.value = true
  aiSummary.value = ''
  experiences.value = []
  searchMode.value = true
  try {
    const res = await searchExperience(keyword.value)
    experiences.value = res.data.experiences || []
    aiSummary.value = res.data.aiSummary || ''
  } finally {
    searching.value = false
  }
}

function resetToDefault() {
  keyword.value = ''
  searchMode.value = false
  experiences.value = []
  aiSummary.value = ''
  searching.value = false
}

// ————— 全部列表（分页+筛选） —————
const allList = ref([])
const listLoading = ref(true)
const listPage = ref(1)
const listSize = ref(10)
const listTotal = ref(0)
const filterCompany = ref('')
const companyOptions = ref([])

async function loadAllList() {
  listLoading.value = true
  try {
    const res = await getExperienceList({
      company: filterCompany.value || undefined,
      page: listPage.value,
      size: listSize.value
    })
    allList.value = res.data.records || []
    listTotal.value = res.data.total || 0
  } finally {
    listLoading.value = false
  }
}

function handleCompanyChange() {
  listPage.value = 1
  loadAllList()
}

function handlePageChange(page) {
  listPage.value = page
  loadAllList()
}

// ————— 热门面经 —————
const hotList = ref([])

async function loadHot() {
  try {
    const res = await getHotExperiences(6)
    hotList.value = res.data || []
  } catch { /* 非关键，静默处理 */ }
}

// 从全部列表提取公司名做筛选项
function updateCompanyOptions() {
  const set = new Set()
  allList.value.forEach(item => {
    if (item.company) set.add(item.company)
  })
  companyOptions.value = Array.from(set)
}

// ————— 详情弹窗 —————
const showDetail = ref(false)
const detail = ref({})

const detailContent = computed(() => {
  if (!detail.value.content) return ''
  return renderMarkdown(detail.value.content)
})

async function handleRowClick(row) {
  try {
    const res = await getExperienceDetail(row.id)
    detail.value = res.data
    showDetail.value = true
  } catch { /* handled */ }
}

// ————— 录入面经 —————
const showCreate = ref(false)
const creating = ref(false)
const createFormRef = ref(null)

const createForm = ref({
  company: '',
  position: '',
  jobType: 'DAILY_INTERN',
  difficultyLevel: 'MEDIUM',
  title: '',
  content: '',
  tags: '',
  source: ''
})

const createRules = {
  company: [{ required: true, message: '请输入公司名', trigger: 'blur' }],
  position: [{ required: true, message: '请输入岗位', trigger: 'blur' }],
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入面经正文', trigger: 'blur' }]
}

async function handleCreate() {
  const valid = await createFormRef.value.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    await createExperience({
      company: createForm.value.company,
      position: createForm.value.position,
      jobType: createForm.value.jobType,
      difficultyLevel: createForm.value.difficultyLevel,
      title: createForm.value.title,
      content: createForm.value.content,
      tags: createForm.value.tags || null,
      source: createForm.value.source || null
    })
    showCreate.value = false
    // 重置表单
    Object.keys(createForm.value).forEach(k => {
      createForm.value[k] = k === 'jobType' ? 'DAILY_INTERN' : k === 'difficultyLevel' ? 'MEDIUM' : ''
    })
    // 刷新列表
    searchMode.value = false
    listPage.value = 1
    await loadAllList()
    updateCompanyOptions()
    ElMessage.success('面经录入成功！')
  } catch {
    ElMessage.error('录入失败，请稍后重试')
  } finally {
    creating.value = false
  }
}

// ————— 初始化 —————
const activeTab = ref('experience')

onMounted(async () => {
  await Promise.all([loadAllList(), loadHot()])
  updateCompanyOptions()
})

function handleTabChange(tab) {
  if (tab === 'notes' && publicNotes.value.length === 0) {
    loadPublicNotes()
  }
}

// ————— 公共笔记 —————
const publicNotes = ref([])
const notesLoading = ref(false)
const notesPage = ref(1)
const notesSize = ref(10)
const notesTotal = ref(0)

async function loadPublicNotes() {
  notesLoading.value = true
  try {
    const res = await getPublicKnowledgeList({ page: notesPage.value, size: notesSize.value })
    publicNotes.value = res.data.records || []
    notesTotal.value = res.data.total || 0
  } catch {
    // 非关键，静默处理
  } finally {
    notesLoading.value = false
  }
}

function handleNotesPageChange(page) {
  notesPage.value = page
  loadPublicNotes()
}

function handleNoteClick(row) {
  // 使用公开详情弹窗
  getPublicKnowledgeDetail(row.id).then(res => {
    detail.value = {
      title: row.title,
      content: res.data?.content || '',
      company: row.categoryName,
      position: row.tags || '',
      viewCount: row.viewCount
    }
    showDetail.value = true
  }).catch(() => { /* handled */ })
}
</script>

<style scoped>
.page-header, .list-toolbar { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 14px; }
.exp-search { display: grid; gap: 16px; background: var(--color-primary-light); }
.search-heading { display: flex; align-items: center; gap: 12px; }
.search-heading h2, .hot-section h2, .list-toolbar h2, .ai-summary h2 { font-size: 16px; }
.search-heading p { margin-top: 3px; color: var(--color-text-secondary); font-size: 13px; }
.search-icon { display: grid; flex: 0 0 auto; place-items: center; width: 38px; height: 38px; border-radius: 11px; background: var(--color-surface); color: var(--color-primary); font-size: 18px; }
.search-bar { display: flex; align-items: stretch; gap: 8px; }
.search-bar .el-input { min-width: 0; }
.search-loading { padding: var(--space-xl); text-align: center; color: var(--color-text-secondary); }
.search-loading .el-icon { margin-bottom: 7px; color: var(--color-primary); }
.ai-summary h2 { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; color: var(--color-primary); }
.ai-content { white-space: normal; overflow-wrap: anywhere; }
.ai-content :deep(img) { max-width: 100%; }
.ai-content :deep(pre) { overflow-x: auto; }
.dialog-meta { color: var(--color-text-secondary); margin-top: var(--space-md); font-size: 12px; }

.exp-tabs { margin-bottom: var(--space-lg); }
.hot-section { margin-bottom: var(--space-lg); }
.hot-section h2 { margin-bottom: 12px; }
.hot-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 300px), 1fr)); gap: 12px; }
.hot-card { display: flex; min-width: 0; flex-direction: column; gap: 9px; padding: 16px; border: 1px solid var(--color-border); border-radius: 13px; background: var(--color-surface); color: var(--color-text); text-align: left; font: inherit; cursor: pointer; transition: border-color .16s ease; }
.hot-card:hover { border-color: var(--color-primary); }
.hot-card-top, .hot-card-meta { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.hot-card-top { color: var(--color-primary); font-size: 12px; font-weight: 650; }
.hot-card-company, .hot-card-title { overflow-wrap: anywhere; }
.hot-card-title { line-height: 1.5; }
.hot-card-meta { flex-wrap: wrap; margin-top: auto; color: var(--color-text-secondary); font-size: 12px; }

.list-toolbar { margin-bottom: 12px; }
.list-toolbar h2 span { margin-left: 4px; color: var(--color-text-secondary); font-size: 12px; font-weight: 500; }
.company-select { width: min(100%, 172px); }
.result-list { list-style: none; }
.result-row { display: grid; grid-template-columns: minmax(0, 1fr) auto 18px; align-items: center; gap: 15px; width: 100%; padding: 12px 4px; border: 0; border-top: 1px solid var(--color-border); background: transparent; color: var(--color-text); text-align: left; font: inherit; cursor: pointer; }
.result-row:hover strong, .result-row:hover .result-arrow { color: var(--color-primary); }
.result-main { display: grid; min-width: 0; gap: 4px; overflow-wrap: anywhere; }
.result-main > span, .result-meta, .result-arrow { color: var(--color-text-secondary); font-size: 12px; }
.result-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 9px; }
.pagination-wrap { display: flex; justify-content: center; margin-top: var(--space-md); }

@media (max-width: 660px) {
  .result-row { grid-template-columns: minmax(0, 1fr) 18px; gap: 7px 10px; }
  .result-meta { grid-row: 2; }
  .result-arrow { grid-column: 2; grid-row: 1 / span 2; }
}
@media (prefers-reduced-motion: reduce) {
  .hot-card { transition: none; }
}
</style>
