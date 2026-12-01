import request, { handleUnauthorized } from './index'

/** 创建面试（AI出题） */
export function startInterview(data) {
  return request.post('/interview/start', data)
}

/** 提交某题回答 */
export function submitAnswer(recordId, questionId, answer) {
  return request.post(`/interview/${recordId}/questions/${questionId}/answer`, { answer })
}

/** 结束面试（生成报告） */
export function finishInterview(recordId) {
  return request.post(`/interview/${recordId}/finish`)
}

/** 面试详情 */
export function getInterviewDetail(recordId) {
  return request.get(`/interview/${recordId}`)
}

/** 面试历史 */
export function getInterviewHistory(page = 1, size = 10) {
  return request.get('/interview/history', { params: { page, size } })
}

/** 删除面试记录 */
export function deleteInterview(recordId) {
  return request.delete(`/interview/${recordId}`)
}

/** AI生成训练用JD（公司可选） */
export function generateJd(company, position, jobType = 'DAILY_INTERN') {
  return request.get('/interview/jd-search', { params: { company: company || undefined, position, jobType } })
}

/** 岗位字典（三个岗位） */
export function getPositions() {
  return request.get('/positions')
}

/** 提交追问回答 */
export function submitFollowUp(recordId, questionId, answer) {
  return request.post(`/interview/${recordId}/questions/${questionId}/follow-up`, { answer })
}

/**
 * 流式提交回答（SSE）— AI 边评分边推送反馈
 * @returns {AbortController}
 */
export function submitAnswerStream(recordId, questionId, answer, onContent, onResult, onError) {
  return sseRequest(
    `/interview/${recordId}/questions/${questionId}/answer-stream`,
    { answer },
    onContent, onResult, onError
  )
}

/**
 * 流式提交追问（SSE）
 * @returns {AbortController}
 */
export function submitFollowUpStream(recordId, questionId, answer, onContent, onResult, onError) {
  return sseRequest(
    `/interview/${recordId}/questions/${questionId}/follow-up-stream`,
    { answer },
    onContent, onResult, onError
  )
}

/** SSE 通用请求封装 */
function sseRequest(path, body, onContent, onResult, onError) {
  const token = localStorage.getItem('token')
  const controller = new AbortController()

  fetch(`/api${path}`, {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
      'Accept': 'text/event-stream'
    },
    body: JSON.stringify(body),
    signal: controller.signal
  }).then(async response => {
    if (!response.ok) {
      // SSE 不走 axios 拦截器，401 需手动处理：清除登录状态并跳转登录页
      if (response.status === 401) handleUnauthorized()
      const text = await response.text()
      let msg = text
      try { const err = JSON.parse(text); msg = err.message || text } catch {}
      onError({ message: msg })
      return
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    let currentEvent = ''
    let settled = false

    try {
      while (true) {
        const { done, value } = await reader.read()
        if (done) {
          if (!settled && !controller.signal.aborted) onError({ message: '连接已结束，未收到完整结果。' })
          break
        }

        buffer += decoder.decode(value, { stream: true })
        const lines = buffer.split('\n')
        buffer = lines.pop() || ''

        for (const line of lines) {
          if (line.startsWith('event:')) {
            currentEvent = line.substring(6).trim()
          } else if (line.startsWith('data:')) {
            const data = line.substring(5).trim()
            if (currentEvent === 'content') {
              onContent(data)
            } else if (currentEvent === 'result' && !settled) {
              settled = true
              try { onResult(JSON.parse(data)) } catch { onResult(data) }
            } else if (currentEvent === 'error' && !settled) {
              settled = true
              try { onError(JSON.parse(data)) } catch { onError({ message: data }) }
            }
          }
        }
      }
    } catch (err) {
      if (!settled && err.name !== 'AbortError') {
        onError({ message: '流式读取中断: ' + err.message })
      }
    }
  }).catch(err => {
    if (err.name !== 'AbortError') {
      onError({ message: '网络请求失败: ' + err.message })
    }
  })

  return controller
}


/** 获取薄弱知识点分析 */
export function getWeakTopics(recordId) {
  return request.get(`/interview/${recordId}/weak-topics`)
}

/** 薄弱点匹配知识库 */
export function matchKnowledgeNotes(recordId) {
  return request.get(`/interview/${recordId}/match-knowledge`)
}

/** 保存AI反馈到知识库 */
export function saveFeedbackToKnowledge(recordId, questionId) {
  return request.post(`/interview/${recordId}/questions/${questionId}/save-to-knowledge`)
}

/** AI 分析简历 */
export function analyzeResume(resumeContent, position) {
  return request.post('/interview/resume/analyze', null, {
    params: { resumeContent, position }
  })
}

/** Agent 模式 — 开始面试 */
export function startAgentInterview(data) {
  return request.post('/interview/agent/start', data)
}

/** Agent 模式 — 发送消息 */
export function agentChat(recordId, message) {
  return request.post(`/interview/agent/${recordId}/chat`, { message })
}

/** Agent 模式 — 中止面试（后端不调 LLM，按已有评分直接结束） */
export function abortAgentInterview(recordId) {
  return request.post(`/interview/agent/${recordId}/abort`)
}

/**
 * Agent 模式 — 流式对话（SSE）
 * 事件：message(单条 ChatMessageVO JSON) → status({status,totalScore}) → 完成；失败发 error
 * @returns {AbortController}
 */
export function agentChatStream(recordId, message, onMessage, onStatus, onError) {
  const token = localStorage.getItem('token')
  const controller = new AbortController()

  fetch(`/api/interview/agent/${recordId}/chat/stream`, {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
      'Accept': 'text/event-stream'
    },
    body: JSON.stringify({ message }),
    signal: controller.signal
  }).then(async response => {
    if (!response.ok) {
      // SSE 不走 axios 拦截器，401 需手动处理：清除登录状态并跳转登录页
      if (response.status === 401) handleUnauthorized()
      const text = await response.text()
      let msg = text
      try { const err = JSON.parse(text); msg = err.message || text } catch {}
      onError({ message: msg })
      return
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    let currentEvent = ''
    let settled = false

    try {
      while (true) {
        const { done, value } = await reader.read()
        if (done) {
          if (!settled && !controller.signal.aborted) onError({ message: '连接已结束，未收到完整结果。' })
          break
        }

        buffer += decoder.decode(value, { stream: true })
        const lines = buffer.split('\n')
        buffer = lines.pop() || ''

        for (const line of lines) {
          if (line.startsWith('event:')) {
            currentEvent = line.substring(6).trim()
          } else if (line.startsWith('data:')) {
            const data = line.substring(5).trim()
            if (currentEvent === 'message') {
              try { onMessage(JSON.parse(data)) } catch { /* 忽略坏数据 */ }
            } else if (currentEvent === 'status' && !settled) {
              settled = true
              try { onStatus(JSON.parse(data)) } catch { onStatus({}) }
            } else if (currentEvent === 'error' && !settled) {
              settled = true
              try { onError(JSON.parse(data)) } catch { onError({ message: data }) }
            }
          }
        }
      }
    } catch (err) {
      if (!settled && err.name !== 'AbortError') {
        onError({ message: '流式读取中断: ' + err.message })
      }
    }
  }).catch(err => {
    if (err.name !== 'AbortError') {
      onError({ message: '网络请求失败: ' + err.message })
    }
  })

  return controller
}

/** 上传简历文件 */
export function uploadResume(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/resume/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/**
 * 流式结束面试（SSE）— AI 边生成报告边逐字推送给前端
 *
 * @param {number} recordId 面试记录ID
 * @param {function} onContent 每收到一段文字时回调 (text: string) => void
 * @param {function} onDone 生成完成时回调 (data: {avgScore, message}) => void
 * @param {function} onError 出错时回调 (data: {message}) => void
 * @returns {AbortController} 可用于取消请求
 */
export function finishInterviewStream(recordId, onContent, onDone, onError) {
  const token = localStorage.getItem('token')
  const controller = new AbortController()

  fetch(`/api/interview/${recordId}/finish-stream`, {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${token}`,
      'Accept': 'text/event-stream'
    },
    signal: controller.signal
  }).then(async response => {
    if (!response.ok) {
      // SSE 不走 axios 拦截器，401 需手动处理：清除登录状态并跳转登录页
      if (response.status === 401) handleUnauthorized()
      const text = await response.text()
      let msg = text
      try {
        const err = JSON.parse(text)
        msg = err.message || text
      } catch {}
      onError({ message: msg })
      return
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    let currentEvent = ''
    let settled = false
    // 内容队列：用微延迟渲染实现逐字打字机效果
    const contentQueue = []
    let flushing = false

    // 异步逐条消费内容队列，让浏览器有时间重新渲染
    async function flushQueue() {
      flushing = true
      while (contentQueue.length > 0) {
        const text = contentQueue.shift()
        onContent(text)
        // 每 5ms 渲染一个 token，约等于 200 字/秒，接近打字机效果
        await new Promise(r => setTimeout(r, 5))
      }
      flushing = false
    }

    try {
      while (true) {
        const { done, value } = await reader.read()
        if (done) {
          if (!settled && !controller.signal.aborted) onError({ message: '连接已结束，未收到完整结果。' })
          break
        }

        buffer += decoder.decode(value, { stream: true })

        // 按行解析 SSE
        const lines = buffer.split('\n')
        // 最后一行可能不完整，保留到下次
        buffer = lines.pop() || ''

        for (const line of lines) {
          if (line.startsWith('event:')) {
            currentEvent = line.substring(6).trim()
          } else if (line.startsWith('data:')) {
            const data = line.substring(5).trim()
            if (currentEvent === 'content') {
              // 内容事件：加入队列，异步渲染
              contentQueue.push(data)
              if (!flushing) {
                flushQueue()
              }
            } else if (currentEvent === 'done' && !settled) {
              settled = true
              // 等队列清空后再标记完成
              while (contentQueue.length > 0 || flushing) {
                await new Promise(r => setTimeout(r, 10))
              }
              try {
                onDone(JSON.parse(data))
              } catch {
                onDone({ message: '完成' })
              }
            } else if (currentEvent === 'error' && !settled) {
              settled = true
              try {
                onError(JSON.parse(data))
              } catch {
                onError({ message: data })
              }
            }
            // connected 事件忽略（仅用于确认连接建立）
          }
        }
      }
    } catch (err) {
      if (!settled && err.name !== 'AbortError') {
        onError({ message: '流式读取中断: ' + err.message })
      }
    }
  }).catch(err => {
    if (err.name !== 'AbortError') {
      onError({ message: '网络请求失败: ' + err.message })
    }
  })

  return controller
}
