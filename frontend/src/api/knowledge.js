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

/** RAG 语义搜索（混合检索：BM25 + 向量 + AI Reranker 精排） */
export function ragSearch(keyword, topK = 5) {
  return request.get('/knowledge/rag-search', { params: { keyword, topK } })
}

/** 混合检索（BM25 + 向量 + AI Reranker 精排） */
export function hybridSearch(keyword, topK = 5) {
  return request.get('/knowledge/hybrid-search', { params: { keyword, topK } })
}

/** RAG 语义搜索 + AI 问答（检索笔记 + LLM 阅读理解后回答） */
export function ragSearchWithAi(keyword, topK = 10) {
  return request.get('/knowledge/rag-search/ai', { params: { keyword, topK } })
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

/** 维护者公共笔记列表（含待发布与已下架） */
export function getManagePublicKnowledgeList(params) {
  return request.get('/knowledge/manage/public-list', { params })
}

/** 公共笔记发布 / 下架（仅维护者） */
export function updateKnowledgePublishStatus(id, status) {
  return request.put(`/knowledge/${id}/publish-status`, null, { params: { status } })
}

