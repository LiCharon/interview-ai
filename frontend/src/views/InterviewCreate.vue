<template>
  <div class="create-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <h1>开始模拟面试</h1>
        <p>填写岗位信息、JD 和简历，AI 将为你生成个性化面试题</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" size="large">
        <!-- 基础配置 -->
        <div class="card">
          <h3 class="section-title">面试配置</h3>
          <el-form-item label="面试模式" label-width="100px" style="margin-bottom:16px">
            <el-radio-group v-model="form.mode">
              <el-radio-button value="PIPELINE">🎯 固定流程</el-radio-button>
              <el-radio-button value="AGENT">🤖 AI自主面试</el-radio-button>
            </el-radio-group>
            <div v-if="form.mode === 'AGENT'" style="margin-top:8px;color:var(--color-text-secondary);font-size:13px">
              AI 面试官将自主把控面试节奏，根据你的回答动态调整难度，像真实面试一样自然对话
            </div>
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="目标岗位" prop="position">
                <el-input v-model="form.position" placeholder="如：Java后端开发、产品经理、市场运营..." />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="目标公司" prop="company">
                <el-input v-model="form.company" placeholder="如：字节跳动（选填）" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="8">
              <el-form-item label="难度" prop="difficulty">
                <el-select v-model="form.difficulty" style="width:100%">
                  <el-option label="简单" value="EASY" />
                  <el-option label="中等" value="MEDIUM" />
                  <el-option label="困难" value="HARD" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="实习类型" prop="jobType">
                <el-select v-model="form.jobType" style="width:100%">
                  <el-option label="日常实习" value="DAILY_INTERN" />
                  <el-option label="转正实习" value="TRANSFER_INTERN" />
                  <el-option label="全职" value="FULLTIME" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="题目数量" prop="questionCount">
                <el-input-number v-model="form.questionCount" :min="3" :max="10" style="width:100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="侧重方向">
            <el-select v-model="form.focusAreas" multiple filterable allow-create
                       default-first-option placeholder="输入面试侧重点，如：Java基础、竞品分析、财务报表..."
                       style="width:100%">
              <el-option label="💡 直接打字添加自定义方向" value="" disabled />
              <el-option-group label="通用">
                <el-option label="项目经验深挖" value="项目经验深挖" />
                <el-option label="行为面试/软技能" value="行为面试/软技能" />
                <el-option label="行业知识" value="行业知识" />
                <el-option label="英语能力" value="英语能力" />
              </el-option-group>
              <el-option-group label="技术岗参考">
                <el-option label="计算机基础" value="计算机基础" />
                <el-option label="编程语言深度" value="编程语言深度" />
                <el-option label="数据库" value="数据库" />
                <el-option label="系统设计/架构" value="系统设计/架构" />
                <el-option label="算法/数据结构" value="算法/数据结构" />
              </el-option-group>
              <el-option-group label="非技术岗参考">
                <el-option label="行业洞察" value="行业洞察" />
                <el-option label="数据分析" value="数据分析" />
                <el-option label="沟通协作" value="沟通协作" />
                <el-option label="案例分析" value="案例分析" />
                <el-option label="产品思维" value="产品思维" />
              </el-option-group>
            </el-select>
          </el-form-item>
        </div>

        <!-- 岗位JD -->
        <div class="card">
          <h3 class="section-title">
            岗位 JD
            <el-button v-if="form.company" size="small" type="primary" text :loading="jdLoading"
                       @click="handleGenerateJd">
              AI 帮我生成JD
            </el-button>
          </h3>
          <el-form-item prop="jdContent" label-width="0">
            <el-input v-model="form.jdContent" type="textarea" :rows="6"
                      placeholder="粘贴岗位JD原文，或输入公司名后点击「AI帮我生成JD」" />
          </el-form-item>
        </div>

        <!-- 简历 -->
        <div class="card">
          <h3 class="section-title">
            我的简历
            <el-button v-if="form.resumeContent.trim()" size="small" type="warning"
                       :loading="resumeAnalyzing" @click="handleAnalyzeResume">
              🤖 AI 分析简历
            </el-button>
          </h3>
          <el-tabs v-model="resumeTab">
            <el-tab-pane label="粘贴文本" name="text">
              <el-form-item prop="resumeContent" label-width="0">
                <el-input v-model="form.resumeContent" type="textarea" :rows="8"
                          placeholder="粘贴你的简历文本内容..." />
              </el-form-item>
            </el-tab-pane>
            <el-tab-pane label="上传PDF文件" name="file">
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
        </div>

        <!-- 简历分析结果弹窗 -->
        <el-dialog v-model="showResumeAnalysis" title="🤖 AI 简历分析" width="650px" top="5vh">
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

        <!-- 提交 -->
        <el-form-item label-width="0">
          <el-button type="primary" size="large" :loading="submitting" @click="handleStart"
                     style="width:200px">
            {{ submitting ? 'AI 正在出题...' : '开始面试' }}
          </el-button>
          <span v-if="submitting" style="margin-left:12px;color:var(--color-text-secondary)">
            正在分析你的JD和简历，生成个性化题目，预计需要15-30秒...
          </span>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { startInterview, generateJd, uploadResume, analyzeResume, startAgentInterview } from '../api/interview'

const router = useRouter()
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

const form = reactive({
  mode: 'PIPELINE',
  position: '',
  company: '',
  difficulty: 'MEDIUM',
  jobType: 'DAILY_INTERN',
  questionCount: 5,
  focusAreas: ['项目经验深挖', '计算机基础', '数据库'],
  jdContent: '',
  resumeContent: ''
})

const rules = {
  position: [{ required: true, message: '请输入目标岗位', trigger: 'blur' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  jobType: [{ required: true, message: '请选择实习类型', trigger: 'change' }],
  jdContent: [{ required: true, message: '请输入岗位JD', trigger: 'blur' }],
  resumeContent: [
    { required: true, message: '请粘贴简历内容或上传PDF文件', trigger: 'change' }
  ]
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
    form.resumeContent = ''
  } finally {
    resumeUploading.value = false
  }
}

async function handleGenerateJd() {
  if (!form.company) {
    ElMessage.warning('请先输入公司名')
    return
  }
  jdLoading.value = true
  try {
    const res = await generateJd(form.company, form.position, form.jobType)
    form.jdContent = res.data.jd
    ElMessage.success('JD 已生成，你可以在此基础上修改')
  } finally {
    jdLoading.value = false
  }
}

async function handleStart() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (form.mode === 'AGENT') {
      const res = await startAgentInterview({ ...form })
      ElMessage.success('AI 面试官已就绪')
      sessionStorage.setItem(`agent_init_${res.data.recordId}`, JSON.stringify(res.data))
      router.push(`/interview/agent/${res.data.recordId}`)
    } else {
      const res = await startInterview({ ...form })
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
.create-page {
  min-height: 100vh;
  background: var(--color-bg);
}
.section-title {
  font-size: var(--text-base);
  font-weight: 600;
  margin-bottom: var(--space-md);
  display: flex;
  align-items: center;
  gap: var(--space-sm);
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
