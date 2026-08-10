<template>
  <div class="knowledge-detail-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <el-button @click="$router.push('/knowledge')"><el-icon><ArrowLeft /></el-icon>返回知识库</el-button>
        <div class="header-actions">
          <el-button @click="handleTogglePublic" :type="detail.isPublic ? 'warning' : 'success'" plain>
            {{ detail.isPublic ? '设为私有' : '设为公开' }}
          </el-button>
          <el-button type="primary" @click="$router.push(`/knowledge/${detail.id}/edit`)">
            <el-icon><Edit /></el-icon>编辑
          </el-button>
        </div>
      </div>

      <div class="card" v-loading="loading">
        <!-- 元信息 -->
        <div class="detail-meta">
          <el-tag :type="detail.category === 'RESUME_MATERIAL' ? 'success' : ''" size="default">
            {{ detail.categoryName }}
          </el-tag>
          <el-tag v-if="detail.subcategory" size="default" style="margin-left:8px">{{ detail.subcategory }}</el-tag>
          <span v-if="detail.tags" style="margin-left:12px">
            <el-tag v-for="t in detail.tags.split(',')" :key="t" size="small" type="info" style="margin-right:4px">{{ t }}</el-tag>
          </span>
          <span class="meta-right">
            <el-icon v-if="detail.isPublic === 1" style="color:var(--color-success)"><View /></el-icon>
            <el-icon v-else style="color:var(--color-text-secondary)"><Lock /></el-icon>
            {{ detail.isPublic === 1 ? '公开' : '私有' }}
            · 浏览 {{ detail.viewCount || 0 }}
            · {{ detail.createdAt?.substring(0, 10) }}
          </span>
        </div>

        <!-- AI 摘要 -->
        <div class="ai-summary" v-if="detail.aiSummary">
          <h4>🤖 AI 摘要</h4>
          <p>{{ detail.aiSummary }}</p>
        </div>

        <!-- 来源链接 -->
        <div class="source-link" v-if="detail.sourceUrl">
          <el-link :href="detail.sourceUrl" target="_blank" type="primary">
            <el-icon><Link /></el-icon>参考来源
          </el-link>
        </div>

        <!-- 正文 -->
        <h2>{{ detail.title }}</h2>
        <div class="detail-content" v-html="contentHtml"></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { renderMarkdown } from '../utils/markdown'
import { ElMessage } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { getKnowledgeDetail, toggleKnowledgePublic } from '../api/knowledge'

const route = useRoute()

const loading = ref(false)
const detail = ref({})

const contentHtml = computed(() => {
  if (!detail.value.content) return ''
  return renderMarkdown(detail.value.content)
})

onMounted(async () => {
  loading.value = true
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
  try {
    await toggleKnowledgePublic(detail.value.id)
    detail.value.isPublic = detail.value.isPublic === 1 ? 0 : 1
    ElMessage.success(detail.value.isPublic === 1 ? '笔记已公开，将展示在面经库' : '笔记已设为私有')
  } catch {
    ElMessage.error('操作失败')
  }
}
</script>

<style scoped>
.knowledge-detail-page { min-height: 100vh; background: var(--color-bg); }

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--space-lg);
}

.header-actions { display: flex; gap: var(--space-sm); }

.detail-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  margin-bottom: var(--space-lg);
  padding-bottom: var(--space-md);
  border-bottom: 1px solid var(--color-border);
}

.meta-right {
  margin-left: auto;
  font-size: var(--text-xs);
  color: var(--color-text-secondary);
  display: flex;
  align-items: center;
  gap: 2px;
}

.ai-summary {
  background: #f0f5ff;
  border-left: 3px solid var(--color-primary);
  padding: var(--space-md);
  margin-bottom: var(--space-lg);
  border-radius: 0 8px 8px 0;
}
.ai-summary h4 { margin: 0 0 4px; }

.source-link { margin-bottom: var(--space-md); }

.detail-content {
  line-height: 1.8;
  font-size: var(--text-base);
}
.detail-content :deep(pre) {
  background: #1e1e1e;
  color: #d4d4d4;
  padding: var(--space-md);
  border-radius: 8px;
  overflow-x: auto;
}
.detail-content :deep(code) {
  font-family: 'Consolas', 'Courier New', monospace;
  font-size: 0.9em;
}
.detail-content :deep(blockquote) {
  border-left: 4px solid var(--color-primary);
  margin: var(--space-md) 0;
  padding: var(--space-sm) var(--space-md);
  background: #f5f7fa;
}
.detail-content :deep(table) {
  border-collapse: collapse;
  width: 100%;
}
.detail-content :deep(th), .detail-content :deep(td) {
  border: 1px solid var(--color-border);
  padding: var(--space-sm) var(--space-md);
  text-align: left;
}
</style>
