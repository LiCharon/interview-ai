<template>
  <div class="manage-page">
    <NavBar />
    <main class="container">
      <div class="page-head">
        <div>
          <h1>题库维护</h1>
          <p class="sub">公共题库按岗位维护，学生端只读已发布内容。下架不删除，历史报告仍按当时的快照回看。</p>
        </div>
        <el-button type="primary" @click="openCreate">新增题目</el-button>
      </div>

      <div class="filters">
        <el-select v-model="query.positionCode" placeholder="选择岗位" style="width:180px" @change="load">
          <el-option v-for="p in positions" :key="p.code" :label="p.name" :value="p.code" />
        </el-select>
        <el-select v-model="query.questionType" placeholder="全部题型" clearable style="width:180px" @change="load">
          <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
        <span class="hint">共 {{ rows.length }} 条</span>
      </div>

      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="question" label="题目" min-width="300" show-overflow-tooltip />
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
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status !== 'PUBLISHED'" link type="success" @click="changeStatus(row, 'PUBLISHED')">发布</el-button>
            <el-button v-else link type="warning" @click="changeStatus(row, 'UNPUBLISHED')">下架</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="dialogVisible" :title="form.id ? '编辑题目' : '新增题目'" width="760px" top="6vh">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
          <el-form-item label="题目" prop="question">
            <el-input v-model="form.question" type="textarea" :rows="3" placeholder="场景题请写明目标与约束" />
          </el-form-item>
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="题型" prop="questionType">
                <el-select v-model="form.questionType" style="width:100%">
                  <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="难度">
                <el-select v-model="form.difficulty" style="width:100%">
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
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

          <el-divider content-position="left">岗位设置</el-divider>
          <div v-for="row in form.positions" :key="row.code" class="position-block">
            <div class="position-row">
              <el-checkbox v-model="row.enabled">{{ row.name }}</el-checkbox>
              <el-select v-model="row.priority" :disabled="!row.enabled" style="width:110px">
                <el-option :value="1" label="优先级 1" />
                <el-option :value="2" label="优先级 2" />
                <el-option :value="3" label="优先级 3" />
              </el-select>
              <el-input v-model="row.followUpDirection" :disabled="!row.enabled"
                        placeholder="追问方向，如：如何证明慢在数据库？" style="flex:1" />
            </div>
            <el-input v-if="row.enabled" v-model="row.scoringText" type="textarea" :rows="2"
                      class="scoring-input"
                      placeholder="该岗位的评分要点，用中文分号分隔，如：排查是否分层；能否说出证据；是否覆盖异常" />
          </div>
        </el-form>
        <template #footer>
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
        </template>
      </el-dialog>
    </main>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import NavBar from '../components/NavBar.vue'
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
.manage-page {
  min-height: 100vh;
  background: var(--color-bg);
}
.container {
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--space-xl) var(--space-lg);
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: var(--space-lg);
}
.page-head h1 {
  font-size: var(--text-lg);
  margin-bottom: 6px;
}
.sub {
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  max-width: 720px;
}
.filters {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.hint {
  color: var(--color-text-secondary);
  font-size: 12px;
}
.position-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}
.position-block {
  margin-bottom: 16px;
}
.scoring-input {
  margin-top: 2px;
}
.position-row :deep(.el-checkbox) {
  width: 110px;
}
</style>
