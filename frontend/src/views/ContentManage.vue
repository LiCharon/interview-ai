<template>
  <main class="page-container manage-page">
    <header class="page-header">
      <div>
        <h1>公共资料维护</h1>
        <p>管理面经和公开笔记的发布状态。内容下架后，历史面试报告仍可回看。</p>
      </div>
    </header>

    <section class="card content-table" aria-label="公共资料列表">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="面经" name="experience">
          <div class="filters">
            <el-input v-model="expQuery.company" aria-label="公司" placeholder="按公司筛选" clearable class="company-filter"
                      @keyup.enter="reloadExperiences" @clear="reloadExperiences" />
            <el-select v-model="expQuery.status" aria-label="面经状态" placeholder="全部状态" clearable class="status-filter"
                       @change="reloadExperiences">
              <el-option v-for="o in statusOptions" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
            <el-button :icon="Search" @click="reloadExperiences">查询</el-button>
            <span class="count">{{ expTotal }} 条</span>
          </div>
          <el-table :data="expRows" v-loading="expLoading" empty-text="当前筛选条件下暂无面经">
            <el-table-column prop="company" label="公司" width="130" />
            <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
            <el-table-column prop="position" label="岗位" width="140" show-overflow-tooltip />
            <el-table-column label="状态" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="tagType(row.status)" size="small">{{ statusLabel(row.status, row.isPublic) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="version" label="版本" width="80" align="center" />
            <el-table-column label="更新时间" width="130">
              <template #default="{ row }">{{ formatDate(row.updatedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="88" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status !== 'PUBLISHED'" link type="success"
                           @click="changeExperienceStatus(row, 'PUBLISHED')">发布</el-button>
                <el-button v-else link type="warning" @click="changeExperienceStatus(row, 'UNPUBLISHED')">下架</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="expTotal > expSize" class="pager">
            <el-pagination background layout="prev, pager, next" :pager-count="5" :total="expTotal" :page-size="expSize"
                           :current-page="expPage" @current-change="handleExpPage" />
          </div>
        </el-tab-pane>

        <el-tab-pane label="公共笔记" name="notes">
          <div class="filters">
            <el-select v-model="noteQuery.status" aria-label="笔记状态" placeholder="全部状态" clearable class="status-filter"
                       @change="reloadNotes">
              <el-option v-for="o in statusOptions" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
            <span class="count">{{ noteTotal }} 条</span>
          </div>
          <el-table :data="noteRows" v-loading="noteLoading" empty-text="当前筛选条件下暂无公开笔记">
            <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
            <el-table-column label="分类" width="110" align="center">
              <template #default="{ row }">{{ row.category === 'RESUME_MATERIAL' ? '简历素材' : '面试笔记' }}</template>
            </el-table-column>
            <el-table-column prop="userId" label="提交用户" width="110" align="center" />
            <el-table-column label="状态" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="tagType(row.status, row.isPublic)" size="small">{{ statusLabel(row.status, row.isPublic) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="version" label="版本" width="80" align="center" />
            <el-table-column label="更新时间" width="130">
              <template #default="{ row }">{{ formatDate(row.updatedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="88" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status !== 'PUBLISHED'" link type="success"
                           @click="changeNoteStatus(row, 'PUBLISHED')">发布</el-button>
                <el-button v-else link type="warning" @click="changeNoteStatus(row, 'UNPUBLISHED')">下架</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="noteTotal > noteSize" class="pager">
            <el-pagination background layout="prev, pager, next" :pager-count="5" :total="noteTotal" :page-size="noteSize"
                           :current-page="notePage" @current-change="handleNotePage" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>
  </main>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { getManageExperienceList, updateExperienceStatus } from '../api/experience'
import { getManagePublicKnowledgeList, updateKnowledgePublishStatus } from '../api/knowledge'

const activeTab = ref('experience')
const statusOptions = [
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'UNPUBLISHED', label: '已下架' },
  { value: 'DRAFT', label: '草稿 / 待发布' }
]

const expQuery = reactive({ company: '', status: '' })
const expRows = ref([])
const expLoading = ref(false)
const expPage = ref(1)
const expSize = ref(10)
const expTotal = ref(0)

const noteQuery = reactive({ status: '' })
const noteRows = ref([])
const noteLoading = ref(false)
const notePage = ref(1)
const noteSize = ref(10)
const noteTotal = ref(0)

function statusLabel(status, isPublic) {
  if (status === 'DRAFT' && isPublic === 1) return '待发布'
  return { PUBLISHED: '已发布', UNPUBLISHED: '已下架', DRAFT: '草稿' }[status] || status || '-'
}

function tagType(status, isPublic) {
  if (status === 'PUBLISHED') return 'success'
  if (status === 'UNPUBLISHED') return 'warning'
  return isPublic === 1 ? 'info' : 'info'
}

function formatDate(value) {
  return value ? String(value).substring(0, 10) : '-'
}

async function loadExperiences() {
  expLoading.value = true
  try {
    const res = await getManageExperienceList({
      company: expQuery.company || undefined,
      status: expQuery.status || undefined,
      page: expPage.value,
      size: expSize.value
    })
    expRows.value = res.data?.records || []
    expTotal.value = res.data?.total || 0
  } finally {
    expLoading.value = false
  }
}

async function loadNotes() {
  noteLoading.value = true
  try {
    const res = await getManagePublicKnowledgeList({
      status: noteQuery.status || undefined,
      page: notePage.value,
      size: noteSize.value
    })
    noteRows.value = res.data?.records || []
    noteTotal.value = res.data?.total || 0
  } finally {
    noteLoading.value = false
  }
}

function reloadExperiences() {
  expPage.value = 1
  loadExperiences()
}

function reloadNotes() {
  notePage.value = 1
  loadNotes()
}

function handleExpPage(page) {
  expPage.value = page
  loadExperiences()
}

function handleNotePage(page) {
  notePage.value = page
  loadNotes()
}

function handleTabChange(tab) {
  if (tab === 'notes' && noteRows.value.length === 0) loadNotes()
}

async function confirmUnpublish(name) {
  try {
    await ElMessageBox.confirm(
      `下架后学生端不再显示这条${name}，内容不会被删除，历史面试报告不受影响。确认下架？`,
      '确认下架',
      { type: 'warning', confirmButtonText: '下架', cancelButtonText: '取消' }
    )
    return true
  } catch {
    return false
  }
}

async function changeExperienceStatus(row, status) {
  if (status === 'UNPUBLISHED' && !await confirmUnpublish('面经')) return
  await updateExperienceStatus(row.id, status)
  ElMessage.success(status === 'PUBLISHED' ? '面经已发布' : '面经已下架')
  await loadExperiences()
}

async function changeNoteStatus(row, status) {
  if (status === 'UNPUBLISHED' && !await confirmUnpublish('笔记')) return
  await updateKnowledgePublishStatus(row.id, status)
  ElMessage.success(status === 'PUBLISHED' ? '笔记已发布' : '笔记已下架')
  await loadNotes()
}

onMounted(loadExperiences)
</script>

<style scoped>
.filters { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }
.company-filter { width: 200px; }
.status-filter { width: 150px; }
.count { margin-left: auto; color: var(--color-text-secondary); font-size: 12px; }
.content-table :deep(.el-table) { width: 100%; --el-table-header-bg-color: var(--color-bg); --el-table-header-text-color: var(--color-text-secondary); }
.content-table :deep(.el-table .el-table__cell) { padding-block: 11px; }
.pager { display: flex; justify-content: center; margin-top: var(--space-md); }

@media (max-width: 500px) {
  .company-filter { width: 100%; }
  .status-filter { width: 128px; }
}
</style>
