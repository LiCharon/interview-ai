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

/** 维护者面经列表（含草稿与已下架） */
export function getManageExperienceList(params) {
  return request.get('/experience/manage/list', { params })
}

/** 面经发布 / 下架（仅维护者） */
export function updateExperienceStatus(id, status) {
  return request.put(`/experience/${id}/status`, null, { params: { status } })
}
