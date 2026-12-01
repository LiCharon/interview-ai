<template>
  <main class="room-page focus-page">
    <!-- 顶栏 -->
    <header class="room-header focus-header">
      <div class="header-left">
        <el-button text @click="handleBack">
          <el-icon><ArrowLeft /></el-icon> 退出练习
        </el-button>
        <span v-if="questions.length" class="question-progress">
          第 {{ currentIndex + 1 }} / {{ questions.length }} 题
        </span>
      </div>
      <div class="header-center">
        <span class="interview-info"><el-icon><Microphone /></el-icon> {{ detail.position || '模拟面试' }}
          <template v-if="detail.company"> · {{ detail.company }}</template>
        </span>
      </div>
      <div class="header-right">
        <el-button v-if="allAnswered && detail.status === 'IN_PROGRESS' && !streamingDone"
                   type="success" :loading="generatingReport" :disabled="generatingReport || voiceBusy || streamingActive || submittingFollowUp"
                   @click="handleFinish">
          {{ generatingReport ? '正在生成报告，请稍候...' : '结束面试，生成报告' }}
        </el-button>
        <el-button v-if="streamingDone || detail.status === 'COMPLETED'" type="primary"
                   @click="$router.push(`/interview/${recordId}/report`)">
          查看完整报告
        </el-button>
      </div>
    </header>

    <!-- 主体 -->
    <div class="room-body" v-if="currentQuestion">
      <nav class="card question-map" aria-label="题目进度">
        <div><strong>题目进度</strong><span>{{ questions.filter(q => q.userAnswer).length }} / {{ questions.length }} 已答</span></div>
        <button v-for="(question, index) in questions" :key="question.questionId"
          type="button" :class="{ answered: question.userAnswer }" :aria-current="currentIndex === index ? 'step' : undefined"
          :aria-label="'第 ' + (index + 1) + ' 题' + (question.userAnswer ? '，已答' : '')"
          :disabled="voiceBusy || submitting || submittingFollowUp || generatingReport" @click="navigateQuestion(index)">{{ index + 1 }}</button>
      </nav>
      <!-- 题目区 -->
      <div class="question-area card">
        <span class="question-type">{{ typeLabel(currentQuestion.type) }}</span>
        <h1 class="question-text">{{ currentQuestion.question }}</h1>
      </div>

      <!-- 回答区 -->
      <div class="answer-area card" v-if="detail.status === 'IN_PROGRESS' && !currentQuestion.userAnswer && !streamingActive">
        <h4>你的回答</h4>
        <el-input v-model="myAnswer" type="textarea" :rows="8"
                  placeholder="在此输入你的回答..."
                  :disabled="submitting" />
        <div class="answer-actions">
          <VoiceAnswer :key="currentQuestion.questionId" :disabled="submitting" :question="currentQuestion.question" @busy-change="voiceBusy = $event"
            @transcript="myAnswer = mergeTranscript(myAnswer, $event.text)" />
          <el-button type="primary" size="large" :loading="submitting"
                     :disabled="!myAnswer.trim() || voiceBusy" @click="handleSubmit">
            {{ submitting ? 'AI 评分中...' : '提交回答' }}
          </el-button>
        </div>
      </div>

      <!-- 流式评分中 -->
      <div class="streaming-area card" v-if="streamingActive && streamingType === 'answer'">
        <h4><span class="pulse-dot"></span> AI 正在评分...</h4>
        <div class="streaming-content" v-if="streamingText">
          <div class="ai-content">{{ streamingText }}</div>
          <span class="cursor-blink">|</span>
        </div>
        <div v-else style="color:var(--color-text-secondary);padding:20px 0;text-align:center">
          <span class="pulse-dot"></span> AI 正在分析你的回答，请稍候...
        </div>
      </div>

      <!-- 流式追问评分中 -->
      <div class="streaming-area card" v-if="streamingActive && streamingType === 'followUp'">
        <h4><span class="pulse-dot"></span> AI 正在评分追问...</h4>
        <div class="streaming-content" v-if="streamingText">
          <div class="ai-content">{{ streamingText }}</div>
          <span class="cursor-blink">|</span>
        </div>
        <div v-else style="color:var(--color-text-secondary);padding:20px 0;text-align:center">
          <span class="pulse-dot"></span> AI 正在分析你的追问回答，请稍候...
        </div>
      </div>

      <!-- 已答：AI反馈 + 追问 -->
      <div class="feedback-area card" v-if="currentQuestion.userAnswer && !streamingActive">
        <h4>
          AI 评分与反馈
          <span :class="scoreClass(currentQuestion.score)">{{ currentQuestion.score }} 分</span>
        </h4>

        <!-- 分数条：优先展示岗位×题型的维度明细，旧数据回落到三维 -->
        <div class="score-bars" v-if="currentQuestion.dimensions && currentQuestion.dimensions.length">
          <div class="score-item" v-for="dim in currentQuestion.dimensions" :key="dim.key">
            <span>{{ dim.label }}</span>
            <el-progress :percentage="scorePercent(dim.score, dim.max)" :color="barColor(scorePercent(dim.score, dim.max))"
                         :stroke-width="8" style="flex:1;margin:0 12px" />
            <span>{{ dim.score }}/{{ dim.max }}</span>
          </div>
        </div>
        <div class="score-bars" v-else-if="currentQuestion.scoreBreakdown">
          <div class="score-item">
            <span>正确性</span>
            <el-progress :percentage="scorePercent(breakdown.correctness, 40)" :color="barColor(scorePercent(breakdown.correctness, 40))"
                         :stroke-width="8" style="flex:1;margin:0 12px" />
            <span>{{ breakdown.correctness }}/40</span>
          </div>
          <div class="score-item">
            <span>深度</span>
            <el-progress :percentage="scorePercent(breakdown.depth, 30)" :color="barColor(scorePercent(breakdown.depth, 30))"
                         :stroke-width="8" style="flex:1;margin:0 12px" />
            <span>{{ breakdown.depth }}/30</span>
          </div>
          <div class="score-item">
            <span>文本表达</span>
            <el-progress :percentage="scorePercent(breakdown.expression, 30)" :color="barColor(scorePercent(breakdown.expression, 30))"
                         :stroke-width="8" style="flex:1;margin:0 12px" />
            <span>{{ breakdown.expression }}/30</span>
          </div>
        </div>

        <!-- AI 文字反馈 -->
        <div class="ai-content" style="margin-top:16px">{{ currentQuestion.feedback }}</div>
        <p v-if="currentQuestion.referenceBasis" class="room-evidence"><el-icon><Reading /></el-icon> 反馈注明的依据 · {{ currentQuestion.referenceBasis }}</p>

        <!-- 补充知识点 -->
        <el-collapse v-if="currentQuestion.supplement" style="margin-top:12px">
          <el-collapse-item title="补充知识点">
            <div class="ai-content">{{ currentQuestion.supplement }}</div>
          </el-collapse-item>
        </el-collapse>

        <!-- AI追问 -->
        <div v-if="detail.status === 'IN_PROGRESS' && currentQuestion.followUpQuestion && currentQuestion.followUpQuestion !== 'null' && !followUpResults[currentQuestion.questionId]" class="follow-up-section">
          <el-alert :title="'追问：' + currentQuestion.followUpQuestion" type="warning"
                    :closable="false" show-icon style="margin-top:12px" />
          <el-input v-model="followUpAnswer" type="textarea" :rows="4"
                    placeholder="回答追问..."
                    :disabled="submittingFollowUp" style="margin-top:12px" />
          <div class="answer-actions">
            <VoiceAnswer :key="currentQuestion.questionId" :disabled="submittingFollowUp" :question="currentQuestion.followUpQuestion" @busy-change="voiceBusy = $event"
              @transcript="followUpAnswer = mergeTranscript(followUpAnswer, $event.text)" />
            <el-button type="primary" size="small" :loading="submittingFollowUp"
                       :disabled="!followUpAnswer.trim() || voiceBusy" @click="handleFollowUpSubmit">
              {{ submittingFollowUp ? 'AI 评分中...' : '提交追问回答' }}
            </el-button>
            <el-button size="small" text :disabled="voiceBusy || submittingFollowUp" @click="handleSkipFollowUp">跳过追问</el-button>
          </div>
        </div>

        <!-- 追问结果 -->
        <div v-if="followUpResults[currentQuestion.questionId]" class="follow-up-result">
          <el-divider />
          <h4>追问评分
            <span v-if="followUpResults[currentQuestion.questionId].totalScore != null" :class="scoreClass(followUpResults[currentQuestion.questionId].totalScore)">
              {{ followUpResults[currentQuestion.questionId].totalScore }} 分
            </span>
          </h4>
          <div class="ai-content">{{ followUpResults[currentQuestion.questionId].feedback }}</div>
          <el-collapse v-if="followUpResults[currentQuestion.questionId].supplement" style="margin-top:8px">
            <el-collapse-item title="补充知识点">
              <div class="ai-content">{{ followUpResults[currentQuestion.questionId].supplement }}</div>
            </el-collapse-item>
          </el-collapse>
        </div>
      </div>

      <!-- 导航 -->
      <div class="room-nav" v-if="currentQuestion.userAnswer">
        <el-button v-if="currentIndex > 0" :disabled="voiceBusy || submitting || submittingFollowUp" @click="navigateQuestion(currentIndex - 1)">
          <el-icon><ArrowLeft /></el-icon>上一题
        </el-button>
        <el-button v-if="currentIndex < questions.length - 1" type="primary"
                   :disabled="voiceBusy || submitting || submittingFollowUp" @click="navigateQuestion(currentIndex + 1)">
          下一题<el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
    </div>

    <!-- 加载中 -->
    <div class="room-body" v-else-if="loading">
      <el-skeleton :rows="8" animated />
    </div>

    <section v-else class="room-body">
      <div class="card room-empty" role="alert">
        <p>{{ loadFailed ? '暂时无法读取这场面试。' : '这场面试没有可作答的题目。' }}</p>
        <el-button v-if="loadFailed" @click="loadRoom">重新加载</el-button>
      </div>
    </section>

    <!-- 流式报告区（SSE） -->
    <div class="room-body" v-if="streamingReportText || generatingReport">
      <div class="card streaming-report">
        <h4 v-if="!streamingDone">
          <span class="pulse-dot"></span> AI 正在生成面试报告...
        </h4>
        <h4 v-else>✅ 面试报告已生成</h4>
        <div class="report-content" v-if="streamingReportText">
          <div class="ai-content" v-html="renderedStreamingReport"></div>
          <span class="cursor-blink" v-if="!streamingDone">|</span>
        </div>
        <div v-else style="color:var(--color-text-secondary);padding:20px 0;text-align:center">
          <span class="pulse-dot"></span> 正在分析你的答题数据，AI 正在撰写报告...
        </div>
      </div>
    </div>
  </main>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getInterviewDetail, submitAnswer, submitFollowUp, submitAnswerStream, submitFollowUpStream, finishInterviewStream } from '../api/interview'
import { renderMarkdown } from '../utils/markdown'
import VoiceAnswer from '../components/VoiceAnswer.vue'

const route = useRoute()
const router = useRouter()
const recordId = route.params.id

const loading = ref(true)
const loadFailed = ref(false)
const voiceBusy = ref(false)
const detail = ref({})
const questions = ref([])
const currentIndex = ref(0)
const myAnswer = ref('')
const submitting = ref(false)
const answerDrafts = new Map()
const followUpDrafts = new Map()
// SSE 流式报告状态
const generatingReport = ref(false)
const streamingReportText = ref('')
const streamingDone = ref(false)
// 追问状态
const followUpAnswer = ref('')
const submittingFollowUp = ref(false)
const followUpResults = ref({})
// 流式评分状态
const streamingText = ref('')
const streamingActive = ref(false)
const streamingType = ref('') // 'answer' | 'followUp'

const currentQuestion = computed(() => questions.value[currentIndex.value] || null)

const allAnswered = computed(() =>
  questions.value.length > 0 && questions.value.every(q => q.userAnswer)
)

const breakdown = computed(() => {
  const q = currentQuestion.value
  if (!q || !q.scoreBreakdown) return { correctness: 0, depth: 0, expression: 0 }
  try {
    const json = typeof q.scoreBreakdown === 'string'
      ? JSON.parse(q.scoreBreakdown) : q.scoreBreakdown
    return {
      correctness: json.correctness,
      depth: json.depth,
      expression: json.expression
    }
  } catch {
    return { correctness: 0, depth: 0, expression: 0 }
  }
})

onMounted(loadRoom)

async function loadRoom() {
  loading.value = true
  loadFailed.value = false
  try {
    const res = await getInterviewDetail(recordId)
    detail.value = res.data
    questions.value = res.data.questions || []
    // 默认跳到第一道未作答的题
    const firstUnanswered = questions.value.findIndex(q => !q.userAnswer)
    currentIndex.value = firstUnanswered >= 0 ? firstUnanswered : 0
    for (const question of questions.value) {
      try {
        const previous = JSON.parse(question.followUps || '[]').find(item => item.answer != null)
        if (previous) followUpResults.value[question.questionId] = {
          totalScore: previous.score, feedback: previous.feedback, supplement: previous.supplement
        }
      } catch {
        // 历史记录可能没有可解析的追问链。
      }
    }
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

function mergeTranscript(draft, text) {
  return draft.trim() ? draft.trimEnd() + '\n' + text : text
}

function navigateQuestion(index) {
  if (index === currentIndex.value) return
  const currentId = currentQuestion.value.questionId
  answerDrafts.set(currentId, myAnswer.value)
  followUpDrafts.set(currentId, followUpAnswer.value)
  currentIndex.value = index
  myAnswer.value = answerDrafts.get(currentQuestion.value.questionId) || ''
  followUpAnswer.value = followUpDrafts.get(currentQuestion.value.questionId) || ''
}

function scorePercent(score, max) {
  return max > 0 && score != null ? Math.max(0, Math.min(100, Math.round(100 * score / max))) : 0
}

async function handleSubmit() {
  submitting.value = true
  const q = currentQuestion.value
  const answerText = myAnswer.value

  // 启动流式评分
  streamingType.value = 'answer'
  streamingText.value = ''
  streamingActive.value = true

  submitAnswerStream(
    recordId, q.questionId, answerText,
    // onContent: AI 反馈逐字推入
    (text) => { streamingText.value += text },
    // onResult: 评分完成
    (data) => {
      q.userAnswer = answerText
      myAnswer.value = ''
      q.referenceBasis = data.referenceBasis
      q.score = data.totalScore
      q.dimensions = data.dimensions || []
      q.scoreBreakdown = { correctness: data.correctness, depth: data.depth, expression: data.expression }
      q.feedback = data.feedback
      q.supplement = data.supplement
      q.followUpQuestion = data.followUpQuestion
      streamingActive.value = false
      submitting.value = false
      ElMessage.success(`得分: ${data.totalScore}`)
    },
    // onError: 出错回退到非流式
    async (err) => {
      streamingActive.value = false
      ElMessage.warning('流式评分异常，切换为同步模式...')
      try {
        const res = await submitAnswer(recordId, q.questionId, answerText)
        q.userAnswer = answerText
        myAnswer.value = ''
        q.referenceBasis = res.data.referenceBasis
        q.score = res.data.totalScore
        q.dimensions = res.data.dimensions || []
        q.scoreBreakdown = { correctness: res.data.correctness, depth: res.data.depth, expression: res.data.expression }
        q.feedback = res.data.feedback
        q.supplement = res.data.supplement
        q.followUpQuestion = res.data.followUpQuestion
        ElMessage.success(`得分: ${res.data.totalScore}`)
      } catch {
        // 拦截器已处理
      } finally {
        submitting.value = false
      }
    }
  )
}

async function handleFollowUpSubmit() {
  submittingFollowUp.value = true
  const q = currentQuestion.value
  const fuAnswer = followUpAnswer.value

  streamingType.value = 'followUp'
  streamingText.value = ''
  streamingActive.value = true

  submitFollowUpStream(
    recordId, q.questionId, fuAnswer,
    (text) => { streamingText.value += text },
    (data) => {
      followUpAnswer.value = ''
      followUpResults.value[q.questionId] = {
        totalScore: data.totalScore,
        feedback: data.feedback,
        supplement: data.supplement
      }
      streamingActive.value = false
      submittingFollowUp.value = false
      ElMessage.success(`追问得分: ${data.totalScore}`)
    },
    async (err) => {
      streamingActive.value = false
      ElMessage.warning('流式评分异常，切换为同步模式...')
      try {
        const res = await submitFollowUp(recordId, q.questionId, fuAnswer)
        followUpAnswer.value = ''
        followUpResults.value[q.questionId] = {
          totalScore: res.data.totalScore,
          feedback: res.data.feedback,
          supplement: res.data.supplement
        }
        ElMessage.success(`追问得分: ${res.data.totalScore}`)
      } catch {
        // 拦截器已处理
      } finally {
        submittingFollowUp.value = false
      }
    }
  )
}

function handleSkipFollowUp() {
  const q = currentQuestion.value
  // 标记为已跳过（不显示追问输入框了）
  followUpResults.value[q.questionId] = { totalScore: null, feedback: '已跳过追问', supplement: null }
  followUpAnswer.value = ''
  ElMessage.info('已跳过追问')
}

const renderedStreamingReport = computed(() => {
  if (!streamingReportText.value) return ''
  return renderMarkdown(streamingReportText.value)
})

// 流式报告区域自动滚动到底部
watch(streamingReportText, async () => {
  if (streamingReportText.value) {
    await nextTick()
    const el = document.querySelector('.streaming-report .report-content')
    if (el) el.scrollTop = el.scrollHeight
  }
})

async function handleFinish() {
  try {
    await ElMessageBox.confirm(
      '确定结束面试并生成报告吗？AI 将实时生成报告，你可以看到逐字输出的过程。',
      '提示',
      { type: 'info' }
    )
  } catch {
    return  // 用户取消
  }

  generatingReport.value = true
  streamingReportText.value = ''
  streamingDone.value = false

  finishInterviewStream(
    recordId,
    // onContent: 每收到一段文字就追加到报告
    (text) => {
      streamingReportText.value += text
    },
    // onDone: 报告生成完成
    (data) => {
      streamingDone.value = true
      generatingReport.value = false
      detail.value.status = 'COMPLETED'
      if (data.avgScore) {
        detail.value.avgScore = parseFloat(data.avgScore)
      }
      ElMessage.success('报告生成完成！')
    },
    // onError: 出错回退
    (data) => {
      generatingReport.value = false
      streamingDone.value = false
      ElMessage.error(data.message || '报告生成失败，请点击按钮重试')
    }
  )
}

function handleBack() {
  if (questions.value.some(q => q.userAnswer) && detail.value.status === 'IN_PROGRESS') {
    ElMessageBox.confirm('面试正在进行中，确定离开吗？已答题目已保存。', '提示', { type: 'warning' })
      .then(() => router.push('/interview/history'))
      .catch(() => {})
  } else {
    router.push('/interview/history')
  }
}

function typeLabel(type) {
  const map = {
    RESUME_DEEP_DIVE: '简历深挖', JD_GAP: 'JD缺口检测',
    TECH_BASIC: '技术基础', BASIC: '基础知识', PROJECT: '项目经验', SCENARIO: '场景题', BEHAVIOR: '行为面试'
  }
  return map[type] || type || '面试题'
}

function scoreClass(score) {
  if (score == null) return ''
  if (score >= 80) return 'score-high'
  if (score >= 60) return 'score-mid'
  return 'score-low'
}

function barColor(percent) {
  if (percent >= 80) return '#18745e'
  if (percent >= 60) return '#5344de'
  return '#af5571'
}
</script>

<style scoped>
.question-map { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding-block: 12px; }
.question-map > div { display: grid; margin-right: 6px; }
.question-map > div > span { color: var(--color-text-secondary); font-size: 12px; }
.question-map button { display: grid; place-items: center; width: 34px; height: 34px; background: #fff; border: 1px solid var(--color-border); border-radius: 9px; color: var(--color-text); cursor: pointer; }
.question-map button.answered { background: #e5f5ef; color: var(--color-success); }
.question-map button[aria-current] { color: #fff; background: var(--color-primary); border-color: var(--color-primary); }
.question-map button:disabled { cursor: default; opacity: .7; }
.room-page .question-area { background: #f0eaff; border-color: #e4dbfb; }
.question-type { display: inline-block; margin-bottom: 8px; padding: 4px 8px; border-radius: 7px; color: #554192; background: #fff; font-size: 12px; font-weight: 700; }
.room-page .question-text { font-size: clamp(18px, 3vw, 27px); font-weight: 720; line-height: 1.45; overflow-wrap: anywhere; }
.room-page .answer-actions { flex-wrap: wrap; align-items: end; }
.answer-actions :deep(.voice-answer) { flex: 1 1 235px; }
.room-evidence { display: flex; align-items: center; gap: 6px; border-radius: 8px; padding: 8px 10px; margin-top: 10px; color: #453880; background: #f3efff; }
.room-empty { display: flex; justify-content: space-between; align-items: center; gap: 8px; }

.room-page {
  min-height: 100vh;
  background: var(--color-bg);
  display: flex;
  flex-direction: column;
}

.room-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
  padding: 0 var(--space-lg);
  height: 52px;
}
.header-left { display: flex; align-items: center; gap: var(--space-md); }
.question-progress { font-size: var(--text-sm); color: var(--color-text-secondary); }
.header-center .interview-info { font-weight: 500; }

.room-body {
  max-width: 930px;
  width: 100%;
  margin: var(--space-lg) auto;
  padding: 0 var(--space-md);
}

.question-text {
  white-space: pre-wrap;
}

.answer-area h4, .feedback-area h4 {
  font-size: var(--text-base);
  margin-bottom: var(--space-md);
}
.answer-actions {
  margin-top: var(--space-md);
  display: flex;
  justify-content: flex-end;
  gap: var(--space-sm);
}

.follow-up-section {
  margin-top: var(--space-md);
  padding: var(--space-md);
  background: #f9f6ff;
  border-radius: 12px;
  border: 1px solid #e8dffb;
}

.follow-up-result h4 {
  font-size: var(--text-base);
  margin-bottom: var(--space-sm);
}

.score-bars { margin: var(--space-md) 0; }
.score-item {
  display: flex;
  align-items: center;
  margin-bottom: var(--space-sm);
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}
.score-item > span:first-child { min-width: 76px; }
.score-item > span:last-child { min-width: 43px; text-align: right; }

.room-nav {
  display: flex;
  justify-content: space-between;
  padding: var(--space-md) 0;
}

/* 流式评分 */
.streaming-area {
  min-height: 180px;
}
.streaming-area h4 {
  font-size: var(--text-base);
  margin-bottom: var(--space-md);
}
.streaming-content {
  max-height: 300px;
  overflow-y: auto;
  line-height: 1.8;
  padding: var(--space-md);
  background: var(--color-bg);
  border-radius: 8px;
  font-size: var(--text-sm);
}

/* 流式报告 */
.streaming-report .report-content {
  max-height: 60vh;
  overflow-y: auto;
  line-height: 1.8;
}
.cursor-blink {
  animation: blink 1s infinite;
  font-weight: bold;
  color: var(--color-primary);
}
@keyframes blink {
  0%, 50% { opacity: 1; }
  51%, 100% { opacity: 0; }
}
.pulse-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--color-primary);
  margin-right: 6px;
  vertical-align: middle;
  animation: pulse 1.5s infinite;
}
@keyframes pulse {
  0%, 100% { opacity: 0.3; transform: scale(0.8); }
  50% { opacity: 1; transform: scale(1.2); }
}
@media (prefers-reduced-motion: reduce) {
  .cursor-blink, .pulse-dot { animation: none; }
}
@media (max-width: 580px) {
  .room-header.focus-header { display: flex; flex-wrap: wrap; height: auto; min-height: 52px; padding: 6px 12px; }
  .room-header .header-center { flex: 1 1 auto; text-align: right; }
  .room-header .header-right:not(:empty) { flex: 1 0 100%; display: flex; justify-content: flex-end; }
}
</style>
