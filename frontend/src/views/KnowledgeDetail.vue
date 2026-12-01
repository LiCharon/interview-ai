<template>
  <main class="page-container knowledge-detail-page">
    <router-link class="note-back" to="/knowledge"><el-icon><ArrowLeft /></el-icon>个人知识库</router-link>
    <header class="page-header">
      <div>
        <h1>{{ detail.title || '笔记详情' }}</h1>
        <p v-if="detail.id" class="note-meta">
          <el-icon><View v-if="detail.isPublic === 1" /><Lock v-else /></el-icon>
          <span>{{ detail.isPublic === 1 ? '公开' : '私有' }}</span>
          <span>·</span>
          <span>浏览 {{ detail.viewCount || 0 }}</span>
          <template v-if="detail.createdAt">
            <span>·</span><span>{{ detail.createdAt.substring(0, 10) }}</span>
          </template>
        </p>
      </div>
      <div v-if="detail.id" class="note-actions">
        <el-button :loading="updatingVisibility" @click="handleTogglePublic">{{ detail.isPublic ? '设为私有' : '设为公开' }}</el-button>
        <el-button type="primary" :icon="Edit" @click="$router.push(`/knowledge/${detail.id}/edit`)">编辑</el-button>
      </div>
    </header>

    <div v-if="loading" class="card"><el-skeleton :rows="5" animated /></div>
    <article v-else-if="detail.id" class="card note-article">
      <div v-if="detail.categoryName || detail.subcategory || detail.tags" class="note-tags">
        <el-tag v-if="detail.categoryName" :type="detail.category === 'RESUME_MATERIAL' ? 'success' : 'primary'">
          {{ detail.categoryName }}
        </el-tag>
        <el-tag v-if="detail.subcategory" type="info">{{ detail.subcategory }}</el-tag>
        <el-tag v-for="tag in detail.tags?.split(',') || []" :key="tag" type="info">{{ tag }}</el-tag>
      </div>

      <section v-if="detail.aiSummary" class="ai-summary">
        <h2><el-icon><MagicStick /></el-icon> AI 摘要</h2>
        <p>{{ detail.aiSummary }}</p>
      </section>

      <div class="detail-content" v-html="contentHtml"></div>

      <div v-if="detail.sourceUrl" class="source-link">
        <el-link :href="detail.sourceUrl" target="_blank" rel="noopener noreferrer" :icon="Link" type="primary">参考来源</el-link>
      </div>
    </article>
    <div v-else class="card"><el-empty description="暂时无法加载这篇笔记" /></div>
  </main>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { renderMarkdown } from '../utils/markdown'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Edit, Link, Lock, MagicStick, View } from '@element-plus/icons-vue'
import { getKnowledgeDetail, toggleKnowledgePublic } from '../api/knowledge'

const route = useRoute()

const loading = ref(true)
const updatingVisibility = ref(false)
const detail = ref({})

const contentHtml = computed(() => {
  if (!detail.value.content) return ''
  return renderMarkdown(detail.value.content)
})

onMounted(async () => {
  try {
    const res = await getKnowledgeDetail(route.params.id)
    detail.value = res.data
  } catch {
    ElMessage.error('加载笔记失败')
  } finally {
    loading.value = false
  }
})

async function handleTogglePublic() {
  updatingVisibility.value = true
  try {
    await toggleKnowledgePublic(detail.value.id)
    detail.value.isPublic = detail.value.isPublic === 1 ? 0 : 1
    ElMessage.success(detail.value.isPublic === 1 ? '笔记已公开，将展示在面经库' : '笔记已设为私有')
  } catch {
    ElMessage.error('操作失败')
  } finally {
    updatingVisibility.value = false
  }
}
</script>

<style scoped>
.note-back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 13px;
  color: var(--color-text-secondary);
  font-size: 13px;
  text-decoration: none;
}
.note-back:hover { color: var(--color-primary); }
.page-header { display: flex; align-items: flex-start; justify-content: space-between; flex-wrap: wrap; gap: 13px; }
.page-header h1 { overflow-wrap: anywhere; }
.note-meta, .note-actions, .note-tags { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.note-actions :deep(.el-button + .el-button) { margin-left: 0; }
.note-article { padding: clamp(20px, 4vw, 40px); }
.note-tags { margin-bottom: var(--space-lg); }
.ai-summary { border: 1px solid var(--color-border); background: var(--color-primary-light); border-radius: 13px; padding: 16px 18px; margin-bottom: var(--space-lg); }
.ai-summary h2 { display: flex; align-items: center; gap: 8px; margin-bottom: 7px; color: var(--color-primary); font-size: 14px; }
.ai-summary p { color: var(--color-text); line-height: 1.7; overflow-wrap: anywhere; }
.source-link { margin-top: var(--space-lg); padding-top: var(--space-md); border-top: 1px solid var(--color-border); }
.detail-content { color: var(--color-text); font-size: var(--text-base); line-height: 1.8; overflow-x: auto; overflow-wrap: anywhere; }
.detail-content :deep(h1), .detail-content :deep(h2), .detail-content :deep(h3) { margin: 1.25em 0 .4em; line-height: 1.35; }
.detail-content :deep(p), .detail-content :deep(ul), .detail-content :deep(ol) { margin-bottom: 12px; }
.detail-content :deep(ul), .detail-content :deep(ol) { padding-inline-start: 22px; }
.detail-content :deep(img) { max-width: 100%; height: auto; }
.detail-content :deep(pre) { margin-block: 12px; padding: var(--space-md); overflow-x: auto; border-radius: 11px; background: #242039; color: #eeeafc; }
.detail-content :deep(code) { font-family: 'Consolas', 'Courier New', monospace; font-size: .9em; }
.detail-content :deep(blockquote) { border-left: 3px solid var(--color-primary); margin: var(--space-md) 0; padding: var(--space-sm) var(--space-md); background: var(--color-primary-light); }
.detail-content :deep(table) { border-collapse: collapse; width: 100%; }
.detail-content :deep(th), .detail-content :deep(td) { border: 1px solid var(--color-border); padding: var(--space-sm) var(--space-md); text-align: left; }
</style>
