import request from './index'

/** 面经列表（分页+筛选） */
export function getExperienceList(params) {
  return request.get('/experience/list', { params })
}

/** 面经详情 */
export function getExperienceDetail(id) {
  return request.get(`/experience/${id}`)
}

/** 智能搜索面经（RAG） */
export function searchExperience(keyword) {
  return request.get('/experience/search', { params: { keyword } })
}

/** 热门面经 */
export function getHotExperiences(limit = 10) {
  return request.get('/experience/hot', { params: { limit } })
}

/** 录入面经 */
export function createExperience(data) {
  return request.post('/experience', data)
}
