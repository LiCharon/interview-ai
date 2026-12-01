<template>
  <div class="create-page">
    <div class="page-container">
      <header class="page-header">
        <div><h1>准备面试</h1><p>选目标岗位，补充简历和岗位要求，再开始练习。</p></div>
        <router-link class="studio-action" to="/interview/history">练习记录</router-link>
      </header>

      <el-form class="create-form" ref="formRef" :model="form" :rules="rules" label-position="top" size="large">
        <div class="create-sections">
        <!-- 基础配置 -->
        <section class="card" id="practice-settings">
          <h2 class="section-title"><span class="step-icon"><el-icon><Operation /></el-icon></span> 面试设置</h2>
          <p v-if="requestedPositionUnavailable" class="position-error">记录中的岗位当前不可选，请重新选择岗位。</p>
          <div v-if="positionsFailed" class="position-error" role="alert">
            岗位目录暂时无法加载 <el-button size="small" @click="loadPositions">重新加载</el-button>
          </div>
          <el-form-item label="面试模式">
            <el-radio-group v-model="form.mode">
              <el-radio-button value="PIPELINE">固定流程</el-radio-button>
              <el-radio-button value="AGENT">AI 自主面试</el-radio-button>
            </el-radio-group>
            <div v-if="form.mode === 'AGENT'" style="margin-top:8px;color:var(--color-text-secondary);font-size:13px">
              AI 面试官将自主把控面试节奏，根据你的回答动态调整难度，像真实面试一样自然对话
            </div>
          </el-form-item>
          <el-row :gutter="16">
            <el-col :xs="24" :sm="12">
              <el-form-item label="目标岗位" prop="positionCode">
                <el-select v-model="form.positionCode" placeholder="选择目标岗位" :loading="positionsLoading" style="width:100%"
                           @change="handlePositionChange">
                  <el-option v-for="p in positions" :key="p.code" :label="p.name" :value="p.code" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="12">
              <el-form-item label="目标公司" prop="company">
                <el-input v-model="form.company" placeholder="如：字节跳动（选填）" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :xs="24" :sm="8">
              <el-form-item label="难度" prop="difficulty">
                <el-select v-model="form.difficulty" style="width:100%">
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="8">
              <el-form-item label="求职类型" prop="jobType">
                <el-select v-model="form.jobType" style="width:100%">
                  <el-option label="日常实习" value="DAILY_INTERN" />
                  <el-option label="转正实习" value="TRANSFER_INTERN" />
                  <el-option label="全职" value="FULLTIME" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :xs="24" :sm="8">
              <el-form-item label="题目数量" prop="questionCount">
                <el-input-number v-model="form.questionCount" :min="3" :max="10" style="width:100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="侧重方向">
            <el-select v-model="form.focusAreas" multiple filterable allow-create
                       default-first-option placeholder="选择或输入训练侧重点"
                       style="width:100%">
              <el-option-group label="训练方向">
                <el-option label="项目经验深挖" value="项目经验深挖" />
                <el-option label="行为面试/软技能" value="行为面试/软技能" />
              </el-option-group>
              <el-option-group label="技术考点">
                <el-option label="计算机基础" value="计算机基础" />
                <el-option label="编程语言深度" value="编程语言深度" />
                <el-option label="数据库" value="数据库" />
                <el-option label="系统设计/架构" value="系统设计/架构" />
                <el-option label="算法/数据结构" value="算法/数据结构" />
              </el-option-group>
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.mode === 'PIPELINE'" label="专项练习主题（可选）">
            <el-input v-model="form.practiceTopic" maxlength="80" show-word-limit
              placeholder="如：请求幂等、异步状态同步" />
            <span class="field-hint">填写后，固定流程会优先安排一道围绕这个主题的问题。</span>
          </el-form-item>
        </section>

        <!-- 简历 -->
        <section class="card" id="practice-resume">
          <h2 class="section-title">
            <span class="step-icon"><el-icon><Postcard /></el-icon></span> 我的简历
            <el-button v-if="form.resumeContent.trim()" size="small" type="warning"
                       :loading="resumeAnalyzing" @click="handleAnalyzeResume">
              AI 分析简历
            </el-button>
          </h2>
          <el-tabs v-model="resumeTab">
            <el-tab-pane label="粘贴文本" name="text">
              <el-form-item prop="resumeContent" label-width="0">
                <el-input v-model="form.resumeContent" type="textarea" :rows="6"
                          placeholder="粘贴你的简历文本内容..." />
              </el-form-item>
            </el-tab-pane>
            <el-tab-pane label="上传 PDF 或 TXT" name="file">
              <el-upload :auto-upload="false" :limit="1" accept=".pdf,.txt"
                         :on-change="handleFileChange" :file-list="fileList"
                         :disabled="resumeUploading">
                <el-button type="primary" plain :loading="resumeUploading">
                  <el-icon><Upload /></el-icon>{{ resumeUploading ? '正在解析...' : '选择文件' }}
                </el-button>
                <template #tip>
                  <div class="el-upload__tip">支持 PDF 和 TXT 文件，不超过 5MB</div>
                </template>
              </el-upload>
            </el-tab-pane>
          </el-tabs>
        </section>

        <!-- 岗位JD -->
        <section class="card" id="practice-jd">
          <h2 class="section-title">
            <span class="step-icon"><el-icon><Document /></el-icon></span> 岗位 JD
            <el-button v-if="form.positionCode" size="small" type="primary" text :loading="jdLoading"
                       @click="handleGenerateJd">
              AI 生成训练用 JD
            </el-button>
          </h2>
          <p class="section-hint">有真实岗位描述可以粘贴，没有也可以生成训练用 JD。</p>
          <el-form-item prop="jdContent" label-width="0">
            <el-input v-model="form.jdContent" type="textarea" :rows="6"
                      placeholder="粘贴真实岗位 JD；没有真实 JD 时，点「AI 生成训练用 JD」"
                      @input="handleJdInput" />
          </el-form-item>
          <el-alert v-if="jdGenerated" type="warning" :closable="false" show-icon
                    title="这是训练用 JD，不是企业真实招聘信息"
                    description="内容由 AI 依据岗位与简历生成，仅用于本次练习。确认后才会用它开始面试。" />
          <el-checkbox v-if="jdGenerated" v-model="form.jdConfirmed" style="margin-top:8px">
            我已确认这份训练用 JD
          </el-checkbox>
        </section>

        <!-- 简历分析结果弹窗 -->
        <el-dialog v-model="showResumeAnalysis" title="AI 简历分析" width="min(650px, calc(100vw - 28px))" top="5vh">
          <div v-if="resumeAnalysis" class="resume-analysis">
            <!-- 综合评分 -->
            <div class="analysis-score-row">
              <div class="analysis-score-ring">
                <el-progress type="circle" :percentage="resumeAnalysis.overallScore || 0"
                             :color="resumeScoreColor(resumeAnalysis.overallScore)"
                             :stroke-width="12" :width="120">
                  <span class="score-text">{{ resumeAnalysis.overallScore || '?' }}分</span>
                </el-progress>
              </div>
              <div class="analysis-score-desc">
                <h4>简历综合评分</h4>
                <p>基于内容完整性、表达清晰度、量化成果、格式规范等维度评估</p>
              </div>
            </div>

            <!-- 匹配度（有岗位时展示） -->
            <div v-if="resumeAnalysis.positionMatch" class="analysis-section" style="margin-top:16px">
              <h4>🎯 岗位匹配度：{{ resumeAnalysis.positionMatch.score }}分</h4>
              <p style="color:var(--color-text-secondary);white-space:pre-wrap">{{ resumeAnalysis.positionMatch.analysis }}</p>
              <div v-if="resumeAnalysis.positionMatch.missingSkills?.length" style="margin-top:8px">
                <el-tag v-for="(skill, i) in resumeAnalysis.positionMatch.missingSkills"
                        :key="i" type="danger" size="small" style="margin:2px 4px">
                  {{ skill }}
                </el-tag>
              </div>
            </div>

            <!-- 亮点 -->
            <div class="analysis-section" v-if="resumeAnalysis.highlights?.length">
              <h4>✅ 亮点</h4>
              <ul>
                <li v-for="(h, i) in resumeAnalysis.highlights" :key="i">{{ h }}</li>
              </ul>
            </div>

            <!-- 不足 -->
            <div class="analysis-section" v-if="resumeAnalysis.weaknesses?.length">
              <h4>⚠️ 不足</h4>
              <ul>
                <li v-for="(w, i) in resumeAnalysis.weaknesses" :key="i">{{ w }}</li>
              </ul>
            </div>

            <!-- 改进建议 -->
            <div class="analysis-section" v-if="resumeAnalysis.suggestions?.length">
              <h4>💡 改进建议</h4>
              <ol>
                <li v-for="(s, i) in resumeAnalysis.suggestions" :key="i">{{ s }}</li>
              </ol>
            </div>
          </div>
          <template #footer>
            <el-button @click="showResumeAnalysis = false">关闭</el-button>
            <el-button type="primary" @click="showResumeAnalysis = false">知道了，我去改</el-button>
          </template>
        </el-dialog>

        </div>
        <aside class="card create-checklist" aria-label="准备清单">
          <h2>这场练习</h2>
          <ul>
            <li><a href="#practice-settings">目标岗位</a><span>{{ form.position || '待选择' }}</span></li>
            <li><a href="#practice-resume">简历</a><span>{{ form.resumeContent.trim() ? '已填写' : '待填写' }}</span></li>
            <li><a href="#practice-jd">岗位 JD</a><span>{{ form.jdContent.trim() ? (jdGenerated && !form.jdConfirmed ? '待确认' : '已填写') : '待准备' }}</span></li>
          </ul>
          <el-button class="start-practice" type="primary" size="large" :loading="submitting"
            :disabled="positionsLoading || positionsFailed" @click="handleStart">
            {{ submitting ? '正在准备面试' : '开始面试' }}
          </el-button>
          <p v-if="submitting" class="field-hint" role="status">AI 正在根据简历和 JD 准备问题。</p>
        </aside>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { startInterview, generateJd, uploadResume, analyzeResume, startAgentInterview, getPositions } from '../api/interview'

const router = useRouter()
const route = useRoute()
const formRef = ref(null)
const submitting = ref(false)
const jdLoading = ref(false)
const resumeUploading = ref(false)
const resumeTab = ref('text')
const fileList = ref([])
// 简历分析状态
const resumeAnalyzing = ref(false)
const showResumeAnalysis = ref(false)
const resumeAnalysis = ref(null)
// 岗位字典与 JD 生成状态
const positions = ref([])
const positionsLoading = ref(true)
const positionsFailed = ref(false)
const requestedPositionUnavailable = ref(false)
const jdGenerated = ref(false)

const form = reactive({
  mode: 'PIPELINE',
  position: '',
  positionCode: '',
  company: '',
  difficulty: 'MEDIUM',
  jobType: 'DAILY_INTERN',
  questionCount: 5,
  focusAreas: ['项目经验深挖', '计算机基础', '数据库'],
  practiceTopic: typeof route.query.practiceTopic === 'string' ? route.query.practiceTopic.slice(0, 80) : '',
  jdContent: '',
  jdConfirmed: false,
  resumeContent: ''
})

const rules = {
  positionCode: [{ required: true, message: '请选择目标岗位', trigger: 'change' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  jobType: [{ required: true, message: '请选择实习类型', trigger: 'change' }],
  jdContent: [{ required: true, message: '请粘贴真实 JD，或先生成训练用 JD', trigger: 'blur' }],
  resumeContent: [
    { required: true, message: '请粘贴简历内容或上传PDF文件', trigger: 'change' }
  ]
}

onMounted(loadPositions)

async function loadPositions() {
  positionsLoading.value = true
  positionsFailed.value = false
  try {
    const res = await getPositions()
    positions.value = res.data || []
    const requested = positions.value.find(position => position.code === route.query.positionCode)
    requestedPositionUnavailable.value = Boolean(route.query.positionCode && !requested)
    const selected = requested || (!route.query.positionCode && positions.value.length === 1 ? positions.value[0] : null)
    if (requestedPositionUnavailable.value) form.practiceTopic = ''
    if (selected) {
      form.positionCode = selected.code
      handlePositionChange(selected.code)
    }
  } catch {
    positionsFailed.value = true
  } finally {
    positionsLoading.value = false
  }
}

function handlePositionChange(code) {
  const target = positions.value.find(p => p.code === code)
  form.position = target ? target.name : ''
  if (target) requestedPositionUnavailable.value = false
}

function handleJdInput(value) {
  // 学生粘贴真实 JD 后，生成标识与确认状态都应失效
  jdGenerated.value = (value || '').includes('【训练用JD')
  form.jdConfirmed = false
}

async function handleAnalyzeResume() {
  if (!form.resumeContent.trim()) {
    ElMessage.warning('请先填写简历内容')
    return
  }
  resumeAnalyzing.value = true
  try {
    const res = await analyzeResume(form.resumeContent, form.position || null)
    resumeAnalysis.value = res.data
    showResumeAnalysis.value = true
    ElMessage.success('简历分析完成')
  } catch {
    // 拦截器已处理
  } finally {
    resumeAnalyzing.value = false
  }
}

function resumeScoreColor(score) {
  if (!score) return '#909399'
  if (score >= 80) return '#67c23a'
  if (score >= 60) return '#e6a23c'
  return '#f56c6c'
}

async function handleFileChange(file) {
  resumeUploading.value = true
  try {
    const res = await uploadResume(file.raw)
    const content = res.data.content
    if (!content || content.trim().length < 10) {
      ElMessage.warning('简历解析内容过少，请检查文件是否为文字型PDF（扫描件无法提取文字），建议粘贴文本')
      fileList.value = []
      return
    }
    form.resumeContent = content
    resumeTab.value = 'text'
    ElMessage.success('简历解析成功')
  } catch {
    // axios 拦截器已展示后端错误信息，这里只做清理
    fileList.value = []
  } finally {
    resumeUploading.value = false
  }
}

async function handleGenerateJd() {
  if (!form.positionCode) {
    ElMessage.warning('请先选择目标岗位')
    return
  }
  jdLoading.value = true
  try {
    // 公司可选：没有真实公司时也允许生成，但不能冒充真实招聘
    const res = await generateJd(form.company || '', form.position, form.jobType)
    form.jdContent = res.data.jd
    jdGenerated.value = true
    form.jdConfirmed = false
    ElMessage.success('已生成训练用 JD，请检查并确认')
  } catch {
    // 请求层会提示失败，现有 JD 保留供编辑。
  } finally {
    jdLoading.value = false
  }
}

async function handleStart() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (jdGenerated.value && !form.jdConfirmed) {
    ElMessage.warning('请先确认这份训练用 JD')
    return
  }

  submitting.value = true
  try {
    if (form.mode === 'AGENT') {
      const res = await startAgentInterview({ ...form, practiceTopic: undefined })
      ElMessage.success('AI 面试官已就绪')
      sessionStorage.setItem(`agent_init_${res.data.recordId}`, JSON.stringify(res.data))
      router.push(`/interview/agent/${res.data.recordId}`)
    } else {
      const res = await startInterview({ ...form, practiceTopic: form.practiceTopic.trim() || undefined })
      ElMessage.success(`AI 已生成 ${res.data.questions.length} 道面试题`)
      router.push(`/interview/${res.data.recordId}`)
    }
  } catch {
    // axios 拦截器已展示错误信息
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.create-form { display: grid; grid-template-columns: minmax(0, 1fr) minmax(220px, .34fr); align-items: start; gap: 17px; }
.create-sections { min-width: 0; }
.create-sections .card { scroll-margin-top: 12px; }
.section-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 9px;
  margin-bottom: 13px;
  font-size: 17px;
  font-weight: 720;
}
.section-title > .el-button { margin-inline-start: auto; }
.step-icon { display: grid; width: 33px; height: 33px; place-items: center; border-radius: 9px; color: var(--color-primary); background: var(--color-primary-light); }
.section-hint { margin-bottom: 10px; color: var(--color-text-secondary); }
.field-hint { font-size: 13px; line-height: 1.5; color: var(--color-text-secondary); }
.position-error { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; color: var(--color-danger); }
.create-checklist { position: sticky; top: 20px; }
.create-checklist h2 { font-size: 17px; }
.create-checklist ul { margin: 12px 0 16px; list-style: none; }
.create-checklist li { display: flex; align-items: center; justify-content: space-between; gap: 8px; border-bottom: 1px solid var(--color-border); padding: 9px 0; }
.create-checklist li a { text-decoration: none; }
.create-checklist li span { color: var(--color-text-secondary); text-align: right; }
.start-practice { width: 100%; }
@media (max-width: 1040px) and (min-width: 776px), (max-width: 680px) {
  .create-form { grid-template-columns: minmax(0, 1fr); gap: 0; }
  .create-checklist { position: static; }
}

/* 简历分析 */
.resume-analysis .analysis-score-row {
  display: flex;
  align-items: center;
  gap: var(--space-lg);
  padding-bottom: var(--space-md);
  border-bottom: 1px solid var(--color-border);
}
.resume-analysis .analysis-score-desc h4 {
  margin: 0 0 4px 0;
}
.resume-analysis .analysis-score-desc p {
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  margin: 0;
}
.resume-analysis .analysis-section {
  margin-top: var(--space-md);
}
.resume-analysis .analysis-section h4 {
  margin-bottom: var(--space-xs);
}
.resume-analysis .analysis-section ul,
.resume-analysis .analysis-section ol {
  padding-left: 20px;
  color: var(--color-text-secondary);
  font-size: var(--text-sm);
  line-height: 1.8;
}
.score-text {
  font-size: 24px;
  font-weight: 700;
}
</style>
