<template>
  <div class="knowledge-create-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <el-button @click="$router.back()"><el-icon><ArrowLeft /></el-icon>返回</el-button>
        <h1>{{ isEdit ? '编辑笔记' : '新建笔记' }}</h1>
      </div>

      <div class="card">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
          <el-form-item label="标题" prop="title">
            <el-input v-model="form.title" placeholder="笔记标题，如「HashMap 源码分析」「项目亮点总结」" maxlength="200" show-word-limit />
          </el-form-item>

          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="分类" prop="category">
                <el-select v-model="form.category" style="width:100%">
                  <el-option label="面试笔记" value="INTERVIEW_NOTE" />
                  <el-option label="简历素材" value="RESUME_MATERIAL" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="子分类">
                <el-input v-model="form.subcategory" placeholder="如: Java / 前端 / 算法 / 项目" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-form-item label="来源链接">
            <el-input v-model="form.sourceUrl" placeholder="参考文章的URL（可选）" />
          </el-form-item>

          <el-form-item label="正文" prop="content">
            <el-input v-model="form.content" type="textarea" :rows="16"
                      placeholder="支持 Markdown 格式，写完后 AI 会自动生成标签和摘要..." />
          </el-form-item>

          <el-form-item>
            <div class="form-actions">
              <el-button @click="$router.back()">取消</el-button>
              <el-button type="primary" :loading="saving" @click="handleSave">
                {{ isEdit ? '保存修改' : '创建笔记' }}
              </el-button>
            </div>
          </el-form-item>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { createKnowledge, updateKnowledge, getKnowledgeDetail } from '../api/knowledge'

const route = useRoute()
const router = useRouter()
const isEdit = ref(false)
const editId = ref(null)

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
  const id = route.params.id
  if (id) {
    isEdit.value = true
    editId.value = id
    try {
      const res = await getKnowledgeDetail(id)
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
    }
  }
})

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    if (isEdit.value) {
      await updateKnowledge({
        id: Number(editId.value),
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
.knowledge-create-page { min-height: 100vh; background: var(--color-bg); }

.page-header {
  display: flex;
  align-items: center;
  gap: var(--space-lg);
  margin-bottom: var(--space-lg);
}

.page-header h1 { margin: 0; }

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-md);
  width: 100%;
}
</style>
