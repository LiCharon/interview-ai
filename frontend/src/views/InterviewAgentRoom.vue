<template>
  <main class="agent-room focus-page">
    <!-- 顶部栏 -->
    <header class="agent-header focus-header">
      <div class="header-left">
        <el-button text @click="handleBack">
          <el-icon><ArrowLeft /></el-icon> 退出练习
        </el-button>
      </div>
      <div class="header-center">
        <span class="header-position"><el-icon><Microphone /></el-icon> {{ detail.position || 'AI 自主面试' }}</span>
        <span v-if="detail?.company" class="header-company">@{{ detail.company }}</span>
        <el-tag v-if="questionCount > 0" size="small" type="info" style="margin-left:8px">
          第{{ questionCount }}题
        </el-tag>
      </div>
      <div class="header-right">
        <el-button v-if="interviewStatus === 'IN_PROGRESS'" size="small" :disabled="initialLoading || loadFailed || sending || voiceBusy"
                   @click="handleEndConfirm">
          结束面试
        </el-button>
        <el-button v-else size="small" type="success"
                   @click="$router.push(`/interview/${recordId}/report`)">
          查看报告
        </el-button>
      </div>
    </header>

    <!-- 消息列表 -->
    <div class="chat-area" ref="chatAreaRef">
      <div class="chat-messages">
        <div v-if="initialLoading" class="card"><el-skeleton :rows="5" animated /></div>
        <div v-else-if="loadFailed" class="card agent-error" role="alert">
          <p>暂时无法恢复面试内容。</p>
          <el-button @click="loadConversation">重新加载</el-button>
        </div>
        <div v-else-if="!messages.length && interviewStatus !== 'IN_PROGRESS'" class="card">这场练习已结束，可以查看报告。</div>
        <template v-for="(msg, index) in messages" :key="index">
          <!-- AI 消息 -->
          <div v-if="msg.role === 'assistant'" class="msg-row msg-ai">
            <div class="msg-avatar" aria-hidden="true"><el-icon><Microphone /></el-icon></div>
            <div class="msg-body">
              <div v-if="msg.content && !['ask_question', 'evaluate_answer', 'finish_interview'].includes(msg.actionType)" class="msg-bubble ai-bubble" v-html="renderMarkdown(msg.content)"></div>
              <!-- 出题 -->
              <div v-if="msg.actionType === 'ask_question'" class="msg-card question-card">
                <div class="card-label">面试题</div>
                <div class="card-question">{{ msg.question }}</div>
                <el-tag size="small" effect="plain">{{ typeLabel(msg.questionType) }}</el-tag>
              </div>
              <!-- 评分 -->
              <div v-if="msg.actionType === 'evaluate_answer'" class="msg-card score-card">
                <div class="score-header">
                  <span class="score-badge" :class="scoreClass(msg.score)">{{ msg.score }}分</span>
                  <span class="score-label">AI 评分</span>
                </div>
                <div class="score-breakdown">
                  <div class="score-item">
                    <span class="score-dim">{{ dimLabel(msg, 0) }}</span>
                    <el-progress :percentage="pct(msg.correctness, 40)" :color="barColor(msg.correctness, 40)" :stroke-width="8" />
                  </div>
                  <div class="score-item">
                    <span class="score-dim">{{ dimLabel(msg, 1) }}</span>
                    <el-progress :percentage="pct(msg.depth, 30)" :color="barColor(msg.depth, 30)" :stroke-width="8" />
                  </div>
                  <div class="score-item">
                    <span class="score-dim">{{ dimLabel(msg, 2) }}</span>
                    <el-progress :percentage="pct(msg.expression, 30)" :color="barColor(msg.expression, 30)" :stroke-width="8" />
                  </div>
                </div>
                <div v-if="msg.feedback" class="score-feedback">{{ msg.feedback }}</div>
                <el-collapse v-if="msg.supplement" class="score-supplement">
                  <el-collapse-item title="补充知识点">
                    {{ msg.supplement }}
                  </el-collapse-item>
                </el-collapse>
                <!-- 追问 -->
                <div v-if="msg.followUpQuestion" class="follow-up-alert">
                  <span>追问 · {{ msg.followUpQuestion }}</span>
                </div>
              </div>
              <!-- 结束 -->
              <div v-if="msg.actionType === 'finish_interview'" class="msg-card finish-card">
                <div class="finish-header">面试结束</div>
                <div v-if="msg.content">{{ msg.content }}</div>
                <div v-if="msg.score != null" class="finish-score">综合评分：{{ msg.score }}分</div>
              </div>
            </div>
          </div>

          <!-- 用户消息 -->
          <div v-if="msg.role === 'user'" class="msg-row msg-user">
            <div class="msg-body">
              <div class="msg-bubble user-bubble">{{ msg.content }}</div>
            </div>
            <div class="msg-avatar user-avatar" aria-hidden="true"><el-icon><User /></el-icon></div>
          </div>
        </template>

        <!-- 等待中... -->
        <div v-if="sending" class="msg-row msg-ai" role="status" aria-label="AI 正在准备反馈">
          <div class="msg-avatar" aria-hidden="true"><el-icon><Microphone /></el-icon></div>
          <div class="msg-body">
            <div class="msg-bubble ai-bubble typing-indicator">
              <span></span><span></span><span></span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="input-area" v-if="interviewStatus === 'IN_PROGRESS' && !initialLoading && !loadFailed">
      <label class="composer-label" for="agent-answer">你的回答</label>
      <el-input id="agent-answer" v-model="inputText" type="textarea" :rows="3"
        placeholder="输入你的回答" :disabled="sending" />
      <div class="composer-actions">
        <VoiceAnswer :disabled="sending || ending" :question="latestQuestion" @busy-change="voiceBusy = $event"
          @transcript="inputText = inputText.trim() ? inputText.trimEnd() + '\n' + $event.text : $event.text" />
        <el-button type="primary" :loading="sending" :disabled="!inputText.trim() || voiceBusy" @click="handleSend">
          {{ sending ? '等待反馈' : '提交回答' }}
        </el-button>
      </div>
    </div>

    <!-- 结束确认弹窗 -->
    <el-dialog v-model="showEndDialog" title="确认结束" width="min(390px, calc(100vw - 28px))">
      <p>确定结束这场面试？系统会结算已保存的评分。</p>
      <template #footer>
        <el-button @click="showEndDialog = false">取消</el-button>
        <el-button type="danger" :loading="ending" @click="handleEndInterview">确认结束</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick, watch } from 'vue'
import { useRouter, useRoute, onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { renderMarkdown } from '../utils/markdown'
import VoiceAnswer from '../components/VoiceAnswer.vue'
import { agentChat, agentChatStream, abortAgentInterview, getInterviewDetail } from '../api/interview'

const router = useRouter()
const route = useRoute()
const recordId = ref(Number(route.params.id))

const messages = ref([])
const inputText = ref('')
const sending = ref(false)
const initialLoading = ref(true)
const loadFailed = ref(false)
const voiceBusy = ref(false)
const ending = ref(false)
const showEndDialog = ref(false)
const interviewStatus = ref('IN_PROGRESS')
const questionCount = ref(0)
const detail = reactive({ position: '', company: '' })
const questionTypes = ref({}) // questionId → questionType，评分消息按题型显示维度

const chatAreaRef = ref(null)

const latestQuestion = computed(() => {
  for (let index = messages.value.length - 1; index >= 0; index--) {
    const message = messages.value[index]
    if (message.role === 'assistant' && (message.question || message.followUpQuestion)) {
      return message.question || message.followUpQuestion
    }
  }
  return ''
})

onMounted(loadConversation)

async function loadConversation() {
  initialLoading.value = true
  loadFailed.value = false
  messages.value = []
  try {
    const saved = sessionStorage.getItem(`agent_init_${recordId.value}`)
    const response = await getInterviewDetail(recordId.value)
    if (response.data) {
      detail.position = response.data.position
      detail.company = response.data.company
      interviewStatus.value = response.data.status || 'IN_PROGRESS'
    }
    if (saved) {
      processResponse(JSON.parse(saved))
      sessionStorage.removeItem(`agent_init_${recordId.value}`)
    } else if (interviewStatus.value === 'IN_PROGRESS') {
      const resumed = await agentChat(recordId.value, '__resume__')
      processResponse(resumed.data)
    }
    questionCount.value = response.data?.questionCount || questionCount.value
  } catch {
    loadFailed.value = true
  } finally {
    initialLoading.value = false
  }
}

function handleChatMessage(msg) {
  if (msg.actionType === 'ask_question') {
    questionCount.value++
    if (msg.questionId) questionTypes.value[msg.questionId] = msg.questionType
  }
  messages.value.push(msg)
}

function processResponse(data) {
  if (data.messages) {
    for (const msg of data.messages) handleChatMessage(msg)
  }
  interviewStatus.value = data.status || 'IN_PROGRESS'
  if (data.status === 'COMPLETED') {
    messages.value.push({
      role: 'assistant',
      content: `面试结束！综合评分：${data.avgScore || '?'}分`,
      actionType: 'finish_interview',
      score: data.avgScore
    })
  }
}

// 发送回答：SSE 流式，评分/出题/结束逐条到达（延迟人感大降）
function handleSend() {
  const text = inputText.value.trim()
  if (!text || sending.value || voiceBusy.value || loadFailed.value) return

  const messageIndex = messages.value.length
  messages.value.push({ role: 'user', content: text })
  inputText.value = ''
  sending.value = true

  agentChatStream(recordId.value, text,
    // message 事件：单条 AI 消息（评分→出题/追问/结束）
    (msg) => {
      handleChatMessage(msg)
      scrollToBottom()
    },
    // status 事件：本轮结束
    (status) => {
      interviewStatus.value = status.status || 'IN_PROGRESS'
      if (status.avgScore != null) {
        messages.value.push({
          role: 'assistant',
          content: `面试结束！综合评分：${status.avgScore}分`,
          actionType: 'finish_interview',
          score: status.avgScore
        })
      }
      sending.value = false
      scrollToBottom()
    },
    // error 事件
    (err) => {
      ElMessage.error(err.message || 'AI 响应失败，请重试')
      if (messages.value.length === messageIndex + 1) {
        messages.value.splice(messageIndex, 1)
        inputText.value = text
      }
      sending.value = false
      scrollToBottom()
    })
}

function handleEndConfirm() {
  showEndDialog.value = true
}

async function handleEndInterview() {
  ending.value = true
  try {
    // 走专门的 abort 接口：不依赖 AI 理解"结束"指令，按已有评分直接结算，失败兜底可重试
    const res = await abortAgentInterview(recordId.value)
    if (res.data) {
      processResponse(res.data)
    }
    showEndDialog.value = false
  } catch {
    ElMessage.error('结束面试失败，请重试')
  } finally {
    ending.value = false
  }
}

function handleBack() {
  router.push('/interview/history')
}

onBeforeRouteLeave((to, from, next) => {
  if (interviewStatus.value === 'IN_PROGRESS' && messages.value.length > 0) {
    ElMessageBox.confirm('面试还在进行中，确定要离开吗？', '提示', {
      confirmButtonText: '确定离开',
      cancelButtonText: '继续面试',
      type: 'warning'
    }).then(() => next()).catch(() => next(false))
  } else {
    next()
  }
})

async function scrollToBottom() {
  await nextTick()
  if (chatAreaRef.value) {
    chatAreaRef.value.scrollTop = chatAreaRef.value.scrollHeight
  }
}

watch(messages, () => scrollToBottom(), { deep: true })

function typeLabel(type) {
  const map = {
    RESUME_DEEP_DIVE: '简历深挖',
    JD_GAP: 'JD缺口',
    TECH_BASIC: '技术基础',
    PROJECT: '项目经验',
    BEHAVIOR: '行为面试'
  }
  return map[type] || type
}

function scoreClass(score) {
  if (score == null) return ''
  if (score >= 80) return 'score-high'
  if (score >= 60) return 'score-mid'
  return 'score-low'
}

// BEHAVIOR 行为题评 结构/具体性/反思，其他题型评 正确性/深度/表达
function dimLabel(msg, idx) {
  if (questionTypes.value[msg.questionId] === 'BEHAVIOR') {
    return ['结构', '具体性', '反思'][idx]
  }
  return ['正确性', '深度', '文本表达'][idx]
}

function pct(val, max) {
  if (val == null) return 0
  return Math.round((val / max) * 100)
}

function barColor(val, max) {
  const p = val == null ? 0 : val / max
  if (p >= 0.8) return '#18745e'
  if (p >= 0.6) return '#5344de'
  if (p >= 0.4) return '#8f5519'
  return '#ac3e58'
}
</script>

<style scoped>
.agent-room {
  display: flex;
  flex-direction: column;
  height: 100dvh;
  min-height: 350px;
  background: var(--color-bg);
}

/* 顶部栏 */
.agent-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 20px;
  background: #fff;
  border-bottom: 1px solid var(--color-border);
  z-index: 10;
}
.header-center {
  font-size: 16px;
  font-weight: 600;
}
.header-company { color: var(--color-text-secondary); font-weight: 400; margin-left: 4px; }

/* 聊天区 */
.chat-area {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
}
.chat-messages {
  max-width: 890px;
  margin: 0 auto;
}

/* 消息行 */
.msg-row {
  display: flex;
  gap: 10px;
  margin-bottom: 20px;
  align-items: flex-start;
}
.msg-ai { justify-content: flex-start; }
.msg-user { justify-content: flex-end; }
.msg-avatar {
  width: 40px; height: 40px;
  border-radius: 11px;
  display: flex; align-items: center; justify-content: center;
  font-size: 20px;
  background: var(--color-primary-light);
  color: var(--color-primary);
  flex-shrink: 0;
}
.msg-body { min-width: 0; max-width: 83%; overflow-wrap: anywhere; }
.user-avatar { color: #21705f; background: #dff3ec; }

/* 气泡 */
.msg-bubble {
  padding: 12px 16px;
  border-radius: 12px;
  line-height: 1.6;
  font-size: 14px;
}
.ai-bubble {
  background: #fff;
  border: 1px solid var(--color-border);
  border-top-left-radius: 4px;
}
.user-bubble {
  background: #ede8ff;
  color: #302253;
  white-space: pre-wrap;
  border-top-right-radius: 4px;
}

/* 卡片 */
.msg-card {
  margin-top: 8px;
  padding: 16px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid var(--color-border);
}
.msg-row .question-card { margin-top: 0; background: #f0eaff; border-color: #e4dbfb; }
.question-card .card-label { font-size: 12px; color: var(--color-text-secondary); margin-bottom: 6px; }
.question-card .card-question { font-size: 15px; font-weight: 600; margin-bottom: 8px; line-height: 1.6; }

.score-card .score-header { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.score-badge {
  font-size: 28px; font-weight: 700; padding: 4px 12px;
  border-radius: 8px;
}
.score-badge.score-high { background: #e8f8e8; color: #18745e; }
.score-badge.score-mid { background: #fdf6ec; color: #8f5519; }
.score-badge.score-low { background: #fde8ec; color: #ac3e58; }
.score-label { color: var(--color-text-secondary); font-size: 13px; }
.score-breakdown { margin-bottom: 10px; }
.score-item { display: flex; align-items: center; gap: 10px; margin-bottom: 6px; }
.score-dim { width: 70px; font-size: 12px; color: var(--color-text-secondary); text-align: right; }
.score-item .el-progress { flex: 1; }
.score-feedback { color: var(--color-text-secondary); font-size: 14px; line-height: 1.6; }
.score-supplement { margin-top: 10px; }

.follow-up-alert {
  margin-top: 12px;
  padding: 10px 14px;
  background: #f3efff;
  border-left: 4px solid #5344de;
  border-radius: 4px;
  font-size: 14px;
}

.finish-card {
  text-align: center;
  background: #e8f7f0;
  border-color: #18745e;
}
.finish-header { font-size: 20px; font-weight: 700; margin-bottom: 8px; }
.finish-score { margin-top: 12px; font-size: 18px; font-weight: 600; color: #18745e; }

/* 输入区 */
.input-area {
  padding: 16px 20px;
  background: #fff;
  border-top: 1px solid var(--color-border);
  max-width: 890px;
  margin: 0 auto;
  width: 100%;
}

/* 打字指示器 */
.typing-indicator {
  display: flex; gap: 6px; padding: 16px;
}
.typing-indicator span {
  width: 8px; height: 8px;
  border-radius: 50%;
  background: #ccc;
  animation: blink 1.4s infinite;
}
.typing-indicator span:nth-child(2) { animation-delay: 0.2s; }
.typing-indicator span:nth-child(3) { animation-delay: 0.4s; }
@keyframes blink {
  0%, 60%, 100% { opacity: 0.3; transform: scale(0.8); }
  30% { opacity: 1; transform: scale(1); }
}
.composer-label { display: block; font-weight: 700; margin-bottom: 6px; }
.composer-actions { display: flex; justify-content: space-between; align-items: end; flex-wrap: wrap; gap: 10px; margin-top: 9px; }
.composer-actions :deep(.voice-answer) { flex: 1 1 236px; }
.agent-error { display: flex; justify-content: space-between; gap: 10px; align-items: center; }
@media (max-width: 520px) {
  .agent-header { padding: 8px 10px; }
  .header-center { font-size: 13px; }
  .header-center .header-company { display: none; }
  .chat-area, .input-area { padding: 12px; }
  .msg-avatar { width: 31px; height: 31px; font-size: 16px; }
  .msg-body { max-width: calc(100% - 41px); }
}
@media (prefers-reduced-motion: reduce) {
  .typing-indicator span { animation: none; }
}
</style>
