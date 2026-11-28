import request from './index'

/** 维护者题库列表（含草稿与已下架） */
export function listManageQuestions(params) {
  return request.get('/bank/manage/questions', { params })
}

/** 题目详情（编辑回填） */
export function getQuestionDetail(id) {
  return request.get(`/bank/questions/${id}`)
}

/** 新增题目 */
export function createQuestion(data) {
  return request.post('/bank/questions', data)
}

/** 编辑题目 */
export function updateQuestion(id, data) {
  return request.put(`/bank/questions/${id}`, data)
}

/** 发布 / 下架 */
export function updateQuestionStatus(id, status) {
  return request.put(`/bank/questions/${id}/status`, null, { params: { status } })
}
