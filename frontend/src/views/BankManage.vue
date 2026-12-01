<template>
  <main class="page-container manage-page">
    <header class="page-header">
      <div>
        <h1>题库维护</h1>
        <p>按岗位筛选、编辑和发布面试题。题目下架后，历史报告仍可回看。</p>
      </div>
      <el-button type="primary" size="large" :icon="Plus" @click="openCreate">新增题目</el-button>
    </header>

    <section class="card bank-table">
      <div class="table-toolbar">
        <h2>题目列表 <span>{{ rows.length }} 条</span></h2>
        <div class="filters">
          <el-select v-model="query.positionCode" aria-label="岗位" placeholder="选择岗位" class="table-filter" @change="load">
            <el-option v-for="p in positions" :key="p.code" :label="p.name" :value="p.code" />
          </el-select>
          <el-select v-model="query.questionType" aria-label="题型" placeholder="全部题型" clearable class="table-filter" @change="load">
            <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" empty-text="当前筛选条件下暂无题目">
        <el-table-column prop="question" label="题目" min-width="260" show-overflow-tooltip />
        <el-table-column prop="questionType" label="题型" width="120">
          <template #default="{ row }">{{ typeLabel(row.questionType) }}</template>
        </el-table-column>
        <el-table-column prop="knowledgePoint" label="知识点" width="140" show-overflow-tooltip />
        <el-table-column prop="priority" label="优先级" width="90" align="center" />
        <el-table-column prop="status" label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="version" label="版本" width="80" align="center" />
        <el-table-column label="操作" width="126" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status !== 'PUBLISHED'" link type="success" @click="changeStatus(row, 'PUBLISHED')">发布</el-button>
            <el-button v-else link type="warning" @click="changeStatus(row, 'UNPUBLISHED')">下架</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑题目' : '新增题目'" width="min(760px, calc(100vw - 32px))" top="6vh">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="题目" prop="question">
          <el-input v-model="form.question" type="textarea" :rows="3" placeholder="场景题请写明目标与约束" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="8">
            <el-form-item label="题型" prop="questionType">
              <el-select v-model="form.questionType" style="width:100%">
                <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="难度">
              <el-select v-model="form.difficulty" style="width:100%">
                <el-option label="简单" value="EASY" />
                <el-option label="中等" value="MEDIUM" />
                <el-option label="困难" value="HARD" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="8">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width:100%">
                <el-option label="草稿" value="DRAFT" />
                <el-option label="已发布" value="PUBLISHED" />
                <el-option label="已下架" value="UNPUBLISHED" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="知识点">
          <el-input v-model="form.knowledgePoint" placeholder="如：性能排查、幂等与事务" />
        </el-form-item>
        <el-form-item label="参考材料">
          <el-input v-model="form.referenceMaterial" type="textarea" :rows="2"
                    placeholder="评价时可引用的依据，会随题目一起进入评分上下文" />
        </el-form-item>

        <div class="position-heading">
          <h3>岗位设置</h3>
          <p>选择该题适用的岗位，并分别填写追问方向和评分要点。</p>
        </div>
        <div v-for="row in form.positions" :key="row.code" class="position-block">
          <div class="position-row">
            <el-checkbox v-model="row.enabled">{{ row.name }}</el-checkbox>
            <el-select v-model="row.priority" :disabled="!row.enabled" aria-label="岗位优先级" class="priority-select">
              <el-option :value="1" label="优先级 1" />
              <el-option :value="2" label="优先级 2" />
              <el-option :value="3" label="优先级 3" />
            </el-select>
            <el-input v-model="row.followUpDirection" :disabled="!row.enabled"
                      aria-label="追问方向" placeholder="追问方向，如如何证明慢在数据库？" class="followup-input" />
          </div>
          <el-input v-if="row.enabled" v-model="row.scoringText" type="textarea" :rows="2"
                    aria-label="评分要点"
                    placeholder="该岗位的评分要点，用中文分号分隔，如：排查是否分层；能否说出证据；是否覆盖异常" />
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getPositions } from '../api/interview'
import {
  listManageQuestions,
  getQuestionDetail,
  createQuestion,
  updateQuestion,
  updateQuestionStatus
} from '../api/bank'

const typeOptions = [
  { value: 'TECH_BASIC', label: '基础知识' },
  { value: 'PROJECT', label: '项目经验' },
  { value: 'RESUME_DEEP_DIVE', label: '简历深挖' },
  { value: 'JD_GAP', label: 'JD 缺口' },
  { value: 'SCENARIO', label: '场景题' },
  { value: 'BEHAVIOR', label: '行为面试' }
]

const positions = ref([])
const rows = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const formRef = ref(null)
const query = reactive({ positionCode: '', questionType: '' })

const form = reactive({
  id: null,
  question: '',
  questionType: 'SCENARIO',
  knowledgePoint: '',
  difficulty: 'MEDIUM',
  status: 'DRAFT',
  referenceMaterial: '',
  positions: []
})

const rules = {
  question: [{ required: true, message: '请输入题目', trigger: 'blur' }],
  questionType: [{ required: true, message: '请选择题型', trigger: 'change' }]
}

function typeLabel(v) {
  const hit = typeOptions.find(t => t.value === v)
  return hit ? hit.label : (v || '-')
}

function statusLabel(v) {
  return { PUBLISHED: '已发布', UNPUBLISHED: '已下架', DRAFT: '草稿' }[v] || v
}

function statusType(v) {
  return { PUBLISHED: 'success', UNPUBLISHED: 'warning', DRAFT: 'info' }[v] || 'info'
}

async function load() {
  if (!query.positionCode) return
  loading.value = true
  try {
    const res = await listManageQuestions({
      positionCode: query.positionCode,
      questionType: query.questionType || undefined,
      limit: 100
    })
    rows.value = res.data || []
  } finally {
    loading.value = false
  }
}

function emptyPositionRows() {
  return positions.value.map(p => ({
    code: p.code,
    name: p.name,
    enabled: false,
    priority: 3,
    followUpDirection: '',
    scoringText: ''
  }))
}

function openCreate() {
  form.id = null
  form.question = ''
  form.questionType = 'SCENARIO'
  form.knowledgePoint = ''
  form.difficulty = 'MEDIUM'
  form.status = 'DRAFT'
  form.referenceMaterial = ''
  form.positions = emptyPositionRows()
  dialogVisible.value = true
}

async function openEdit(row) {
  const res = await getQuestionDetail(row.id)
  const detail = res.data
  form.id = detail.id
  form.question = detail.question
  form.questionType = detail.questionType
  form.knowledgePoint = detail.knowledgePoint || ''
  form.difficulty = detail.difficulty || 'MEDIUM'
  form.status = detail.status || 'DRAFT'
  form.referenceMaterial = detail.referenceMaterial || ''
  form.positions = emptyPositionRows()
  for (const setting of detail.positions || []) {
    const target = form.positions.find(p => p.code === setting.positionCode)
    if (target) {
      target.enabled = true
      target.priority = setting.priority || 3
      target.followUpDirection = setting.followUpDirection || ''
      target.scoringText = toText(setting.scoringPoints)
    }
  }
  dialogVisible.value = true
}

/** 评分要点在库里是 JSON 数组，界面上用中文分号编辑，减少手写 JSON 的出错率 */
function toText(scoringPoints) {
  if (!scoringPoints) return ''
  try {
    const arr = JSON.parse(scoringPoints)
    return Array.isArray(arr) ? arr.join('；') : String(scoringPoints)
  } catch {
    return scoringPoints
  }
}

function toJson(text) {
  const arr = (text || '').split(/[；;]/).map(s => s.trim()).filter(Boolean)
  return arr.length ? JSON.stringify(arr) : null
}

async function submit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  const enabled = form.positions.filter(p => p.enabled)
  if (!enabled.length) {
    ElMessage.warning('至少选择一个适用岗位')
    return
  }

  const payload = {
    question: form.question,
    questionType: form.questionType,
    knowledgePoint: form.knowledgePoint,
    difficulty: form.difficulty,
    status: form.status,
    referenceMaterial: form.referenceMaterial,
    positions: enabled.map(p => ({
      positionCode: p.code,
      priority: p.priority,
      followUpDirection: p.followUpDirection,
      scoringPoints: toJson(p.scoringText)
    }))
  }

  saving.value = true
  try {
    if (form.id) {
      await updateQuestion(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createQuestion(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function changeStatus(row, status) {
  if (status === 'UNPUBLISHED') {
    try {
      await ElMessageBox.confirm(
        '下架后学生端不再显示该题，历史记录不受影响。确认下架？',
        '确认下架',
        { type: 'warning', confirmButtonText: '下架', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
  }
  await updateQuestionStatus(row.id, status)
  ElMessage.success(status === 'PUBLISHED' ? '已发布' : '已下架')
  await load()
}

onMounted(async () => {
  const res = await getPositions()
  positions.value = res.data || []
  if (positions.value.length) {
    query.positionCode = positions.value[0].code
    await load()
  }
})
</script>

<style scoped>
.page-header, .table-toolbar, .filters { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; }
.page-header, .table-toolbar { justify-content: space-between; }
.table-toolbar { margin-bottom: 16px; }
.table-toolbar h2 { font-size: 16px; }
.table-toolbar h2 span { margin-left: 4px; color: var(--color-text-secondary); font-size: 12px; font-weight: 500; }
.table-filter { width: 150px; }
.bank-table :deep(.el-table) { width: 100%; --el-table-header-bg-color: var(--color-bg); --el-table-header-text-color: var(--color-text-secondary); }
.bank-table :deep(.el-table .el-table__cell) { padding-block: 11px; }
.position-heading { margin: 24px 0 12px; }
.position-heading h3 { font-size: 15px; }
.position-heading p { margin-top: 4px; color: var(--color-text-secondary); font-size: 12px; }
.position-block { display: grid; gap: 10px; margin-top: 9px; padding: 12px; border: 1px solid var(--color-border); border-radius: 11px; background: var(--color-bg); }
.position-row { display: grid; grid-template-columns: minmax(100px, auto) 110px minmax(0, 1fr); align-items: center; gap: 10px; }
.priority-select { width: 100%; }

@media (max-width: 580px) {
  .table-filter { flex: 1; min-width: 0; }
  .filters { width: 100%; }
  .position-row { grid-template-columns: minmax(0, 1fr) 108px; }
  .followup-input { grid-column: 1 / -1; }
}
</style>
