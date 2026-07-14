import request from './index'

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

/** AI生成模拟JD */
export function generateJd(company, position, jobType = 'DAILY_INTERN') {
  return request.get('/interview/jd-search', { params: { company, position, jobType } })
}

/** 上传简历文件 */
export function uploadResume(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/resume/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
