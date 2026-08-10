<template>
  <div class="exp-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <div class="header-left">
          <h1>面经知识库</h1>
          <p>搜索真实面经，AI 帮你提炼高频题和面试风格</p>
        </div>
        <el-button type="primary" size="large" @click="showCreate = true">
          <el-icon><Plus /></el-icon>贡献面经
        </el-button>
      </div>

      <!-- 搜索栏 -->
      <div class="search-bar">
        <el-input v-model="keyword" size="large" placeholder="搜索面经，如「字节跳动 Java 实习」"
                  clearable @keyup.enter="handleSearch" @clear="resetToDefault">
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

      <!-- 搜索结果 -->
      <div class="card" v-if="searchMode">
        <div v-if="searching" class="search-loading">
          <el-icon class="is-loading" :size="24"><Loading /></el-icon>
          <p>AI 正在分析面经，请耐心等待（最长约 30 秒）…</p>
        </div>
        <template v-else>
          <h3>搜索结果（{{ experiences.length }} 条）</h3>
          <el-table v-if="experiences.length" :data="experiences" stripe @row-click="handleRowClick" style="cursor:pointer">
            <el-table-column prop="company" label="公司" width="120" />
            <el-table-column prop="position" label="岗位" width="140" />
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column prop="viewCount" label="浏览" width="80" align="center" />
            <el-table-column prop="createdAt" label="时间" width="110">
              <template #default="{ row }">{{ row.createdAt?.substring(0, 10) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="未找到相关面经，换个关键词试试" />
        </template>
      </div>

      <!-- 默认视图 -->
      <template v-if="!searchMode">
        <el-tabs v-model="activeTab" @tab-change="handleTabChange">
          <!-- Tab 1: 面经 -->
          <el-tab-pane label="面经" name="experience">
            <!-- 热门面经 -->
            <div class="card" v-if="hotList.length">
              <h3>🔥 热门面经</h3>
              <div class="hot-grid">
                <div class="hot-card" v-for="item in hotList" :key="item.id" @click="handleRowClick(item)">
                  <div class="hot-card-company">{{ item.company }}</div>
                  <div class="hot-card-title">{{ item.title }}</div>
                  <div class="hot-card-meta">
                    <span>{{ item.position }}</span>
                    <span>{{ item.viewCount }} 浏览</span>
                  </div>
                </div>
              </div>
            </div>

            <!-- 全部面经列表 -->
            <div class="card">
              <div class="list-toolbar">
                <h3>全部面经</h3>
                <el-select v-model="filterCompany" placeholder="搜索公司" clearable filterable size="default" @change="loadAllList">
                  <el-option v-for="c in companyOptions" :key="c" :label="c" :value="c" />
                </el-select>
              </div>
              <el-table v-if="allList.length" :data="allList" stripe @row-click="handleRowClick" style="cursor:pointer"
                        v-loading="listLoading">
                <el-table-column prop="company" label="公司" width="120" />
                <el-table-column prop="position" label="岗位" width="140" />
                <el-table-column prop="title" label="标题" show-overflow-tooltip />
                <el-table-column prop="difficultyLevel" label="难度" width="80" align="center">
                  <template #default="{ row }">
                    <el-tag v-if="row.difficultyLevel === 'HARD'" type="danger" size="small">困难</el-tag>
                    <el-tag v-else-if="row.difficultyLevel === 'MEDIUM'" type="warning" size="small">中等</el-tag>
                    <el-tag v-else size="small">简单</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="viewCount" label="浏览" width="80" align="center" />
                <el-table-column prop="createdAt" label="时间" width="110">
                  <template #default="{ row }">{{ row.createdAt?.substring(0, 10) }}</template>
                </el-table-column>
              </el-table>
              <el-empty v-else-if="!listLoading" description="暂无面经，快来贡献第一篇吧" />
              <div class="pagination-wrap" v-if="listTotal > listSize">
                <el-pagination background layout="prev, pager, next" :total="listTotal"
                               :page-size="listSize" :current-page="listPage" @current-change="handlePageChange" />
              </div>
            </div>
          </el-tab-pane>

          <!-- Tab 2: 公共笔记 -->
          <el-tab-pane label="公共笔记" name="notes">
            <div class="card">
              <h3>📝 社区公开笔记</h3>
              <p style="color:var(--color-text-secondary);font-size:var(--text-sm);margin-bottom:var(--space-md)">
                这些是用户公开分享的知识库笔记，涵盖面试准备和简历素材
              </p>
              <el-table v-if="publicNotes.length" :data="publicNotes" stripe @row-click="handleNoteClick" style="cursor:pointer"
                        v-loading="notesLoading">
                <el-table-column prop="title" label="标题" show-overflow-tooltip />
                <el-table-column label="分类" width="100" align="center">
                  <template #default="{ row }">
                    <el-tag :type="row.category === 'RESUME_MATERIAL' ? 'success' : ''" size="small">
                      {{ row.categoryName }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="tags" label="标签" width="200" show-overflow-tooltip>
                  <template #default="{ row }">
                    <template v-if="row.tags">
                      <el-tag v-for="t in row.tags.split(',').slice(0,3)" :key="t" size="small" type="info" style="margin-right:4px">{{ t }}</el-tag>
                    </template>
                    <span v-else style="color:var(--color-text-secondary)">—</span>
                  </template>
                </el-table-column>
                <el-table-column prop="viewCount" label="浏览" width="70" align="center" />
                <el-table-column prop="updatedAt" label="更新时间" width="120" align="center">
                  <template #default="{ row }">{{ row.updatedAt?.substring(0, 10) }}</template>
                </el-table-column>
              </el-table>
              <el-empty v-else-if="!notesLoading" description="暂无公开笔记" />
              <div class="pagination-wrap" v-if="notesTotal > notesSize">
                <el-pagination background layout="prev, pager, next" :total="notesTotal"
                               :page-size="notesSize" :current-page="notesPage" @current-change="handleNotesPageChange" />
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </template>

      <!-- 面经详情弹窗 -->
      <el-dialog v-model="showDetail" :title="detail.title" width="700px">
        <div class="ai-content" v-html="detailContent"></div>
        <div style="margin-top:12px;color:var(--color-text-secondary);font-size:var(--text-xs)">
          {{ detail.company }} · {{ detail.position }} · 浏览 {{ detail.viewCount }}
        </div>
      </el-dialog>

      <!-- 录入面经弹窗 -->
      <el-dialog v-model="showCreate" title="贡献面经" width="650px" :close-on-click-modal="false">
        <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="80px">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="公司" prop="company">
                <el-input v-model="createForm.company" placeholder="如：字节跳动" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="岗位" prop="position">
                <el-input v-model="createForm.position" placeholder="如：Java后端开发" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="实习类型" prop="jobType">
                <el-select v-model="createForm.jobType" style="width:100%">
                  <el-option label="日常实习" value="DAILY_INTERN" />
                  <el-option label="暑期实习" value="TRANSFER_INTERN" />
                  <el-option label="秋招/春招" value="FULLTIME" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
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
            <el-col :span="12">
              <el-form-item label="标签">
                <el-input v-model="createForm.tags" placeholder="用逗号分隔,如：Java,实习,字节" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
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
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { renderMarkdown } from '../utils/markdown'
import { ElMessage } from 'element-plus'
import NavBar from '../components/NavBar.vue'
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
const listLoading = ref(false)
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
.exp-page { min-height: 100vh; background: var(--color-bg); }

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}
.header-left h1 { margin: 0; }
.header-left p { margin: 4px 0 0; color: var(--color-text-secondary); font-size: var(--text-sm); }

.search-bar { display: flex; margin-bottom: var(--space-lg); }
.search-bar .el-input { flex: 1; }

.search-loading {
  text-align: center;
  padding: var(--space-xl);
  color: var(--color-text-secondary);
}
.search-loading .el-icon { margin-bottom: var(--space-sm); }

/* 热门面经卡片 */
.hot-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: var(--space-md);
}
.hot-card {
  border: 1px solid var(--color-border);
  border-radius: 8px;
  padding: var(--space-md);
  cursor: pointer;
  transition: box-shadow .2s, border-color .2s;
}
.hot-card:hover {
  box-shadow: 0 4px 12px rgba(0,0,0,.08);
  border-color: var(--color-primary);
}
.hot-card-company {
  font-weight: 600;
  font-size: var(--text-sm);
  color: var(--color-primary);
}
.hot-card-title {
  margin-top: 6px;
  font-size: var(--text-sm);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.hot-card-meta {
  margin-top: 8px;
  font-size: var(--text-xs);
  color: var(--color-text-secondary);
  display: flex;
  justify-content: space-between;
}

/* 列表工具栏 */
.list-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--space-md);
}
.list-toolbar h3 { margin: 0; }

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: var(--space-md);
}
</style>
