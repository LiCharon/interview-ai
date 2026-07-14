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
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="目标岗位" prop="position">
                <el-input v-model="form.position" placeholder="如：Java后端开发" />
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
            <el-checkbox-group v-model="form.focusAreas">
              <el-checkbox label="java_basics">Java基础</el-checkbox>
              <el-checkbox label="mysql">MySQL</el-checkbox>
              <el-checkbox label="redis">Redis</el-checkbox>
              <el-checkbox label="framework">框架</el-checkbox>
              <el-checkbox label="project">项目经验</el-checkbox>
              <el-checkbox label="algorithm">算法</el-checkbox>
              <el-checkbox label="behavior">行为面试</el-checkbox>
            </el-checkbox-group>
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
          <h3 class="section-title">我的简历</h3>
          <el-tabs v-model="resumeTab">
            <el-tab-pane label="粘贴文本" name="text">
              <el-form-item prop="resumeContent" label-width="0">
                <el-input v-model="form.resumeContent" type="textarea" :rows="8"
                          placeholder="粘贴你的简历文本内容..." />
              </el-form-item>
            </el-tab-pane>
            <el-tab-pane label="上传PDF文件" name="file">
              <el-upload :auto-upload="false" :limit="1" accept=".pdf,.txt"
                         :on-change="handleFileChange" :file-list="fileList">
                <el-button type="primary" plain>
                  <el-icon><Upload /></el-icon>选择文件
                </el-button>
                <template #tip>
                  <div class="el-upload__tip">支持 PDF 和 TXT 文件，不超过 5MB</div>
                </template>
              </el-upload>
            </el-tab-pane>
          </el-tabs>
        </div>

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
import { startInterview, generateJd, uploadResume } from '../api/interview'

const router = useRouter()
const formRef = ref(null)
const submitting = ref(false)
const jdLoading = ref(false)
const resumeTab = ref('text')
const fileList = ref([])

const form = reactive({
  position: '',
  company: '',
  difficulty: 'MEDIUM',
  jobType: 'DAILY_INTERN',
  questionCount: 5,
  focusAreas: ['java_basics', 'mysql', 'redis', 'project'],
  jdContent: '',
  resumeContent: ''
})

const rules = {
  position: [{ required: true, message: '请输入目标岗位', trigger: 'blur' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  jobType: [{ required: true, message: '请选择实习类型', trigger: 'change' }],
  jdContent: [{ required: true, message: '请输入岗位JD', trigger: 'blur' }],
  resumeContent: [
    { required: true, message: '请输入简历内容或上传文件', trigger: 'blur',
      validator: (rule, value, callback) => {
        if (!value && resumeTab.value === 'text') {
          callback(new Error('请粘贴简历内容或上传PDF文件'))
        } else {
          callback()
        }
      }
    }
  ]
}

async function handleFileChange(file) {
  try {
    const res = await uploadResume(file.raw)
    form.resumeContent = res.data.content
    resumeTab.value = 'text'
    ElMessage.success('简历解析成功')
  } catch {
    ElMessage.error('简历文件解析失败')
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
    const res = await startInterview({ ...form })
    ElMessage.success(`AI 已生成 ${res.data.questions.length} 道面试题`)
    router.push(`/interview/${res.data.recordId}`)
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
</style>
