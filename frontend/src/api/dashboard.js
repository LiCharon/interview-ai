import request from './index'

/** 获取仪表盘统计数据 */
export function getDashboard() {
  return request.get('/dashboard')
}
