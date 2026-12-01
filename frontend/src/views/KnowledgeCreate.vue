<template>
  <main class="page-container knowledge-create-page">
    <el-button link :icon="ArrowLeft" class="editor-back" @click="$router.back()">返回</el-button>
    <header class="page-header">
      <div>
        <h1>{{ isEdit ? '编辑笔记' : '新建笔记' }}</h1>
        <p>把面试复盘或项目素材整理成一篇可回查的笔记。</p>
      </div>
    </header>

    <div v-if="loading" class="card"><el-skeleton :rows="5" animated /></div>
    <el-form v-else ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="handleSave">
      <div class="editor-layout">
        <section class="card editor-writing" aria-label="笔记内容">
          <el-form-item label="标题" prop="title">
            <el-input v-model="form.title" placeholder="如 HashMap 源码分析" maxlength="200" show-word-limit size="large" />
          </el-form-item>
          <el-form-item label="正文" prop="content">
            <el-input v-model="form.content" class="editor-content" type="textarea" :rows="15"
                      placeholder="在这里记录面试中的问题、你的思路或项目经验，支持 Markdown。" />
          </el-form-item>
        </section>

        <section class="card editor-options">
          <h2>笔记属性</h2>
          <el-form-item label="分类" prop="category">
            <el-select v-model="form.category" class="category-select">
              <el-option label="面试笔记" value="INTERVIEW_NOTE" />
              <el-option label="简历素材" value="RESUME_MATERIAL" />
            </el-select>
          </el-form-item>
          <el-form-item label="子分类">
            <el-input v-model="form.subcategory" placeholder="如 Java、前端、算法" />
          </el-form-item>
          <el-form-item label="来源链接">
            <el-input v-model="form.sourceUrl" placeholder="参考文章的网址（可选）" />
          </el-form-item>
        </section>
      </div>

      <div class="form-actions">
        <el-button @click="$router.back()">取消</el-button>
        <el-button type="primary" native-type="submit" :loading="saving">
          {{ isEdit ? '保存修改' : '创建笔记' }}
        </el-button>
      </div>
    </el-form>
  </main>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { createKnowledge, updateKnowledge, getKnowledgeDetail } from '../api/knowledge'

const route = useRoute()
const router = useRouter()
const editId = route.params.id
const isEdit = Boolean(editId)
const loading = ref(isEdit)

const formRef = ref(null)
const saving = ref(false)

const form = ref({
  title: '',
  content: '',
  category: 'INTERVIEW_NOTE',
  subcategory: '',
  sourceUrl: ''
})

const rules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入正文', trigger: 'blur' }]
}

// 编辑模式：加载已有笔记
onMounted(async () => {
  if (isEdit) {
    try {
      const res = await getKnowledgeDetail(editId)
      const data = res.data
      form.value = {
        title: data.title || '',
        content: data.content || '',
        category: data.category || 'INTERVIEW_NOTE',
        subcategory: data.subcategory || '',
        sourceUrl: data.sourceUrl || ''
      }
    } catch {
      ElMessage.error('加载笔记失败')
      router.back()
    } finally {
      loading.value = false
    }
  }
})

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    if (isEdit) {
      await updateKnowledge({
        id: Number(editId),
        title: form.value.title,
        content: form.value.content,
        category: form.value.category,
        subcategory: form.value.subcategory || null,
        sourceUrl: form.value.sourceUrl || null
      })
      ElMessage.success('笔记已更新')
    } else {
      await createKnowledge({
        title: form.value.title,
        content: form.value.content,
        category: form.value.category,
        subcategory: form.value.subcategory || null,
        sourceUrl: form.value.sourceUrl || null
      })
      ElMessage.success('笔记创建成功，AI 正在后台分析...')
    }
    router.push('/knowledge')
  } catch {
    ElMessage.error('保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.editor-back { margin-bottom: 13px; color: var(--color-text-secondary); }
.editor-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(210px, 280px);
  align-items: start;
  gap: var(--space-lg);
}
.editor-writing, .editor-options { margin-bottom: 0; }
.editor-options h2 { margin-bottom: 16px; font-size: 16px; }
.category-select { width: 100%; }
.editor-content :deep(textarea) { line-height: 1.75; resize: vertical; }
.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: var(--space-lg);
}
.form-actions :deep(.el-button + .el-button) { margin-left: 0; }

@media (max-width: 760px) {
  .editor-layout { grid-template-columns: minmax(0, 1fr); }
}
</style>
