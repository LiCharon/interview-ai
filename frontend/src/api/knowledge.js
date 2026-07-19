import request from './index'

/** 笔记列表（分页+筛选） */
export function getKnowledgeList(params) {
  return request.get('/knowledge/list', { params })
}

/** 笔记详情 */
export function getKnowledgeDetail(id) {
  return request.get(`/knowledge/${id}`)
}

/** 创建笔记 */
export function createKnowledge(data) {
  return request.post('/knowledge', data)
}

/** 更新笔记 */
export function updateKnowledge(data) {
  return request.put('/knowledge', data)
}

/** 删除笔记 */
export function deleteKnowledge(id) {
  return request.delete(`/knowledge/${id}`)
}

/** RAG 语义搜索 */
export function ragSearch(keyword, topK = 5) {
  return request.get('/knowledge/rag-search', { params: { keyword, topK } })
}

/** 切换公开/私有 */
export function toggleKnowledgePublic(id) {
  return request.put(`/knowledge/${id}/toggle-public`)
}

/** 公开笔记列表（免登录） */
export function getPublicKnowledgeList(params) {
  return request.get('/knowledge/public/list', { params })
}

/** 公开笔记详情（免登录） */
export function getPublicKnowledgeDetail(id) {
  return request.get(`/knowledge/public/${id}`)
}

