<template>
  <div class="voice-answer">
    <div class="voice-actions">
      <el-button
        v-if="state === 'recording'"
        size="small"
        type="danger"
        plain
        @click="stopRecording"
      >结束录音并转写 · {{ elapsed }} / {{ maxSeconds }} 秒</el-button>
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
const voices = shallowRef([])
const readingQuestion = ref(false)
const busy = computed(() => state.value !== 'idle')
const recordLabel = computed(() => ({
  opening: '等待麦克风',
  stopping: '正在结束录音',
  transcribing: '正在转写'
})[state.value] || '语音作答')
const hint = computed(() => {
  if (!canRecord) return '当前页面无法使用麦克风，可以继续文字作答。'
  if (configured.value === false) return '语音识别未启用，可以继续文字作答。'
  if (configured.value === null) return '正在检查语音识别服务。'
  if (!busy.value) return '录音会发送至豆包语音转写，识别文字可在回答框修改。'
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

async function voiceRequest(path, signal, audio) {
  const response = await fetch(`/api/voice/${path}`, {
    method: audio ? 'POST' : 'GET',
    headers: {
      Authorization: `Bearer ${localStorage.getItem('token') || ''}`,
      ...(audio ? { 'Content-Type': 'audio/wav' } : {})
    },
    body: audio,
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
    const settings = await voiceRequest('status', statusRequest.signal)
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
  elapsed.value = 0

  const session = { controller: new AbortController() }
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

    const source = context.createMediaStreamSource(stream)
    session.node = new AudioWorkletNode(context, 'voice-capture', {
      channelCount: 1,
      channelCountMode: 'explicit',
      outputChannelCount: [1],
      processorOptions: { maxSeconds: maxSeconds.value }
    })
    session.node.port.onmessage = ({ data }) => transcribe(session, data)
    session.node.onprocessorerror = () => failSession(session, '录音发生中断，请重录或直接输入。')
    stream.getAudioTracks().forEach(track => {
      track.onended = () => failSession(session, '麦克风已断开，请重录或直接输入。')
    })
    source.connect(session.node)
    // The worklet emits no sound. Keep it connected so the browser schedules it to record.
    session.node.connect(context.destination)
    await context.resume()
    if (currentSession !== session) return

    const started = performance.now()
    state.value = 'recording'
    session.timer = window.setInterval(() => {
      elapsed.value = Math.min(maxSeconds.value, Math.floor((performance.now() - started) / 1000))
      if (elapsed.value >= maxSeconds.value) stopRecording()
    }, 250)
  } catch (error) {
    const denied = error.name === 'NotAllowedError' || error.name === 'PermissionDeniedError'
    failSession(session, denied ? '麦克风权限未开启，请允许后重试或直接输入。' : '无法开始录音，请检查麦克风或直接输入。')
  }
}

function stopRecording() {
  if (state.value !== 'recording' || !currentSession) return
  const session = currentSession
  state.value = 'stopping'
  clearInterval(session.timer)
  session.node.port.postMessage('finish')
  session.stopTimeout = window.setTimeout(() => failSession(session, '录音未能读取，请重录或直接输入。'), 2000)
}

async function transcribe(session, data) {
  if (currentSession !== session) return
  releaseMicrophone(session)
  if (data.length === 0) {
    failSession(session, '录音为空，请重录或直接输入。')
    return
  }
  state.value = 'transcribing'
  const timeout = window.setTimeout(() => {
    failSession(session, '语音识别超时，请重录或直接输入。')
  }, 35000)
  try {
    const result = await voiceRequest('transcribe', session.controller.signal, encodeWav(data))
    if (currentSession !== session) return
    emit('transcript', result)
    if (currentSession !== session) return
    message.value = `已填入 ${(result.durationMs / 1000).toFixed(1)} 秒录音的转写，可编辑后提交。`
    speechRate.value = estimateSpeechRate(result)
    currentSession = null
    state.value = 'idle'
  } catch (error) {
    if (error.name !== 'AbortError') {
      const reply = error instanceof TypeError || error instanceof SyntaxError
        ? '语音转写暂不可用，请重录或直接输入。'
        : error.message
      failSession(session, reply)
    }
  } finally {
    clearTimeout(timeout)
  }
}

function cancelRecording() {
  const session = currentSession
  if (!session) return
  currentSession = null
  session.controller.abort()
  releaseMicrophone(session)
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
  cancelRecording()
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

function encodeWav({ samples, length }) {
  const dataSize = length * 2
  const bytes = new ArrayBuffer(44 + dataSize)
  const header = new DataView(bytes)
  header.setUint32(0, 0x52494646) // RIFF
  header.setUint32(4, 36 + dataSize, true)
  header.setUint32(8, 0x57415645) // WAVE
  header.setUint32(12, 0x666d7420) // fmt
  header.setUint32(16, 16, true)
  header.setUint16(20, 1, true) // PCM
  header.setUint16(22, 1, true) // Mono
  header.setUint32(24, SAMPLE_RATE, true)
  header.setUint32(28, SAMPLE_RATE * 2, true)
  header.setUint16(32, 2, true)
  header.setUint16(34, 16, true)
  header.setUint32(36, 0x64617461) // data
  header.setUint32(40, dataSize, true)
  for (let i = 0; i < length; i++) header.setInt16(44 + i * 2, samples[i], true)
  return bytes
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

.voice-message.is-error {
  color: var(--el-color-danger-dark-2, #b64040);
}
</style>
