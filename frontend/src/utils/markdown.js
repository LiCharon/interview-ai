import { marked } from 'marked'
import DOMPurify from 'dompurify'

/**
 * 全站唯一的 Markdown → 安全 HTML 出口（XSS 防线）
 * marked 负责转换，DOMPurify 负责消毒。
 * 禁止在组件里裸 marked.parse / 其他来源直接进 v-html，一律走本函数。
 */
export function renderMarkdown(text) {
  if (!text) return ''
  return DOMPurify.sanitize(marked.parse(text))
}
