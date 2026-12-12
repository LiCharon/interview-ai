<template>
  <div class="voice-answer">
    <div class="voice-actions">
      <el-button
        v-if="state === 'recording'"
        size="small"
        type="danger"
        plain
        @click="stopRecording"
      >结束录音 · {{ elapsed }} / {{ maxSeconds }} 秒</el-button>
      <el-button
        v-else
        size="small"
        :disabled="disabled || !canRecord || !configured || busy"
        :loading="busy"
        @click="startRecording"
      >{{ recordLabel }}</el-button>
      <el-button v-if="busy" size="small" plain @click="cancelRecording">取消</el-button>
      <el-button
        v-if="question && localVoice"
        size="small"
        plain
        :disabled="disabled || busy"
        :aria-pressed="readingQuestion"
        @click="toggleReading"
      >{{ readingQuestion ? '停止朗读' : '朗读题目' }}</el-button>
    </div>
    <p v-if="message || hint" class="voice-message" :class="{ 'is-error': failed }" aria-live="polite">
      {{ message || hint }}
    </p>
    <div v-if="liveTranscript" class="voice-preview" role="region" aria-label="实时转写">
      {{ liveTranscript }}
    </div>
    <p v-if="speechRate" class="voice-message" aria-live="polite">
      估算语速 {{ speechRate }}（按转写文字计算，录音时长包含停顿）
    </p>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import { handleUnauthorized } from '../api/index'
import captureModule from './voiceCapture.worklet.js?url'

const props = defineProps({
  disabled: Boolean,
  question: { type: String, default: '' }
})
const emit = defineEmits(['transcript', 'busy-change'])

const SAMPLE_RATE = 16000
const canRecord = Boolean(window.isSecureContext && navigator.mediaDevices?.getUserMedia
  && window.AudioContext && window.AudioWorkletNode)
const configured = ref(null)
const maxSeconds = ref(90)
const elapsed = ref(0)
const state = ref('idle')
const message = ref('')
const failed = ref(false)
const speechRate = ref('')
const liveTranscript = ref('')
const voices = shallowRef([])
const readingQuestion = ref(false)
const busy = computed(() => state.value !== 'idle')
const recordLabel = computed(() => ({
  opening: '等待麦克风',
  connecting: '正在连接语音识别',
  stopping: '正在结束录音',
  transcribing: '等待最后一段文字'
})[state.value] || '语音作答')
const hint = computed(() => {
  if (!canRecord) return '当前页面无法使用麦克风，可以继续文字作答。'
  if (configured.value === false) return '语音识别未启用，可以继续文字作答。'
  if (configured.value === null) return '正在检查语音识别服务。'
  if (!busy.value) return '录音时会实时显示识别文字，结束后可在回答框编辑。'
  return ''
})
const localVoice = computed(() => {
  const language = /\p{Script=Han}/u.test(props.question) ? 'zh' : 'en'
  return voices.value.find(voice => voice.localService && voice.lang.toLowerCase().startsWith(language))
})

let currentSession = null
let statusRequest = null
let utterance = null

watch(busy, value => emit('busy-change', value), { flush: 'sync' })
watch(() => props.disabled, value => {
  if (value) {
    cancelRecording()
    stopReading()
  }
})
watch(() => props.question, () => {
  cancelRecording()
  stopReading()
  message.value = ''
  speechRate.value = ''
  liveTranscript.value = ''
})

onMounted(() => {
  updateVoices()
  window.speechSynthesis?.addEventListener('voiceschanged', updateVoices)
  if (canRecord) checkConfiguration()
})

onBeforeUnmount(() => {
  if (currentSession) cancelRecording()
  statusRequest?.abort()
  stopReading()
  window.speechSynthesis?.removeEventListener('voiceschanged', updateVoices)
})

async function voiceRequest(signal) {
  const response = await fetch('/api/voice/status', {
    headers: {
      Authorization: `Bearer ${localStorage.getItem('token') || ''}`
    },
    signal
  })
  if (response.status === 401) handleUnauthorized()
  const result = await response.json()
  if (result.code === 401 || result.code === 1004) handleUnauthorized()
  if (!response.ok || result.code !== 200) throw new Error(result.message || '语音服务暂不可用')
  return result.data
}

async function checkConfiguration() {
  statusRequest = new AbortController()
  const timeout = window.setTimeout(() => {
    statusRequest.abort()
    configured.value = false
    showFailure('暂时无法检查语音识别服务，可以继续文字作答。')
  }, 8000)
  try {
    const settings = await voiceRequest(statusRequest.signal)
    configured.value = settings.configured
    maxSeconds.value = settings.maxSeconds
  } catch (error) {
    if (error.name === 'AbortError') return
    configured.value = false
    showFailure('暂时无法检查语音识别服务，可以继续文字作答。')
  } finally {
    clearTimeout(timeout)
  }
}

async function startRecording() {
  if (busy.value || props.disabled || !configured.value || !canRecord) return
  stopReading()
  message.value = ''
  failed.value = false
  speechRate.value = ''
  liveTranscript.value = ''
  elapsed.value = 0

  const session = {}
  currentSession = session
  state.value = 'opening'
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
    if (currentSession !== session) {
      stream.getTracks().forEach(track => track.stop())
      return
    }
    session.stream = stream
    const context = new AudioContext({ sampleRate: SAMPLE_RATE })
    session.context = context
    if (context.sampleRate !== SAMPLE_RATE) throw new Error('Unexpected sample rate')
    await context.audioWorklet.addModule(captureModule)
    if (currentSession !== session) return

    state.value = 'connecting'
    await openVoiceStream(session)
    if (currentSession !== session) return
    const source = context.createMediaStreamSource(stream)
    session.node = new AudioWorkletNode(context, 'voice-capture', {
      channelCount: 1,
      channelCountMode: 'explicit',
      outputChannelCount: [1],
      processorOptions: { maxSeconds: maxSeconds.value }
    })
    session.node.port.onmessage = ({ data }) => sendCapture(session, data)
    session.node.onprocessorerror = () => failSession(session, '录音发生中断，请重录或直接输入。')
    stream.getAudioTracks().forEach(track => {
      track.onended = () => failSession(session, '麦克风已断开，请重录或直接输入。')
    })
    source.connect(session.node)
    session.node.connect(context.destination)
    await context.resume()
    if (currentSession !== session) return

    const started = performance.now()
    state.value = 'recording'
    session.timer = window.setInterval(() => {
      elapsed.value = Math.min(maxSeconds.value, Math.floor((performance.now() - started) / 1000))
    }, 250)
  } catch (error) {
    const denied = error.name === 'NotAllowedError' || error.name === 'PermissionDeniedError'
    const unavailable = '无法开始录音，请检查麦克风或直接输入。'
    failSession(session, denied ? '麦克风权限未开启，请允许后重试或直接输入。' : session.connectionMessage || unavailable)
  }
}

function openVoiceStream(session) {
  return new Promise((resolve, reject) => {
    const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:'
    const socket = new WebSocket(`${protocol}//${location.host}/api/voice/stream`)
    session.socket = socket
    const onFailure = (text) => {
      session.connectionMessage = text
      reject(new Error(text))
      failSession(session, text)
    }
    session.connectionTimeout = window.setTimeout(() => onFailure('连接语音服务超时，可以继续打字。'), 12000)
    socket.onopen = () => {
      socket.send(JSON.stringify({ type: 'auth', token: localStorage.getItem('token') || '' }))
    }
    socket.onmessage = ({ data }) => {
      if (currentSession !== session) return
      let update
      try {
        update = JSON.parse(data)
      } catch {
        onFailure('无法读取语音识别结果，可以继续打字。')
        return
      }
      switch (update.type) {
        case 'ready':
          clearTimeout(session.connectionTimeout)
          resolve()
          break
        case 'partial':
          liveTranscript.value = update.text
          break
        case 'final':
          finishTranscript(session, update)
          break
        case 'error':
          if (update.unauthorized) handleUnauthorized()
          onFailure(update.message || '语音转写暂不可用，可以继续打字。')
          break
      }
    }
    socket.onerror = () => onFailure('语音连接失败，可以继续打字。')
    socket.onclose = () => onFailure('语音连接已断开，可以继续打字。')
    session.cancelConnection = () => reject(new Error('Recording cancelled'))
  })
}

function stopRecording() {
  if (state.value !== 'recording' || !currentSession) return
  const session = currentSession
  state.value = 'stopping'
  clearInterval(session.timer)
  session.node.port.postMessage('finish')
  session.stopTimeout = window.setTimeout(() => failSession(session, '录音未能读取，可以继续打字。'), 2000)
}

function sendCapture(session, { pcm, finished }) {
  if (currentSession !== session) return
  const socket = session.socket
  if (socket.readyState !== WebSocket.OPEN || socket.bufferedAmount > 65536) {
    failSession(session, '网络无法继续传送录音，可以继续打字。')
    return
  }
  if (pcm) socket.send(pcm)
  if (finished) {
    releaseMicrophone(session)
    state.value = 'transcribing'
    socket.send(JSON.stringify({ type: 'finish' }))
    session.stopTimeout = window.setTimeout(() => failSession(session, '语音识别超时，可以继续打字。'), 15000)
  }
}

function finishTranscript(session, { text, durationMs }) {
  if (currentSession !== session) return
  cancelRecording()
  emit('transcript', { text, durationMs })
  message.value = `已填入 ${(durationMs / 1000).toFixed(1)} 秒录音的转写，可编辑后提交。`
  speechRate.value = estimateSpeechRate({ text, durationMs })
}

function cancelRecording() {
  const session = currentSession
  if (!session) return
  currentSession = null
  clearTimeout(session.connectionTimeout)
  session.cancelConnection?.()
  if (session.socket) {
    session.socket.onopen = null
    session.socket.onmessage = null
    session.socket.onerror = null
    session.socket.onclose = null
    session.socket.close()
  }
  releaseMicrophone(session)
  liveTranscript.value = ''
  state.value = 'idle'
}

function releaseMicrophone(session) {
  clearInterval(session.timer)
  clearTimeout(session.stopTimeout)
  if (session.node) {
    session.node.onprocessorerror = null
    session.node.port.close()
    session.node.disconnect()
    session.node = null
  }
  session.stream?.getTracks().forEach(track => {
    track.onended = null
    track.stop()
  })
  session.stream = null
  if (session.context && session.context.state !== 'closed') session.context.close().catch(() => {})
  session.context = null
}

function failSession(session, text) {
  if (currentSession !== session) return
  const partial = liveTranscript.value
  cancelRecording()
  liveTranscript.value = partial
  showFailure(text)
}

function showFailure(text) {
  failed.value = true
  message.value = text
}

function estimateSpeechRate({ text, durationMs }) {
  if (durationMs < 1000) return ''
  const minutes = durationMs / 60000
  const han = /\p{Script=Han}/gu
  const hanCount = text.match(han)?.length || 0
  const wordCount = text.replace(han, ' ').match(/[\p{L}\p{N}]+(?:[.'’\-][\p{L}\p{N}]+)*/gu)?.length || 0
  const rates = []
  if (hanCount) rates.push(`中文 ${Math.round(hanCount / minutes)} 字/分钟`)
  if (wordCount) rates.push(`${hanCount ? '其他文字 ' : ''}${Math.round(wordCount / minutes)} 词/分钟`)
  return rates.join(' · ')
}

function updateVoices() {
  voices.value = window.speechSynthesis?.getVoices() || []
}

function toggleReading() {
  if (readingQuestion.value) {
    stopReading()
    return
  }
  if (!localVoice.value || !props.question) return
  const current = new SpeechSynthesisUtterance(props.question)
  current.voice = localVoice.value
  current.lang = localVoice.value.lang
  utterance = current
  readingQuestion.value = true
  current.onend = current.onerror = () => {
    if (utterance !== current) return
    utterance = null
    readingQuestion.value = false
  }
  window.speechSynthesis.speak(current)
}

function stopReading() {
  if (!utterance) return
  utterance = null
  readingQuestion.value = false
  window.speechSynthesis.cancel()
}
</script>

<style scoped>
.voice-answer {
  margin: 8px 0;
}

.voice-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.voice-actions > :deep(.el-button) {
  margin-left: 0;
}

.voice-message {
  margin: 6px 0 0;
  color: var(--el-text-color-secondary, #646b78);
  font-size: 12px;
  line-height: 1.5;
}

.voice-preview {
  margin-top: 8px;
  padding: 8px 10px;
  max-height: 120px;
  overflow: auto;
  overflow-wrap: anywhere;
  border-radius: 8px;
  background: var(--color-primary-light);
  color: var(--color-text);
}

.voice-message.is-error {
  color: var(--el-color-danger-dark-2, #b64040);
}
</style>
