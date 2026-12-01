<template>
  <section class="card" aria-labelledby="report-learning-title">
    <h3 id="report-learning-title">薄弱点与下一场练习</h3>
    <template v-if="topics.length">
      <div class="learning-controls">
        <label id="practice-topic-label" for="report-practice-topic">复习主题</label>
        <el-select id="report-practice-topic" v-model="selectedIndex" aria-labelledby="practice-topic-label">
          <el-option v-for="(topic, index) in topics" :key="index" :value="index" :label="topic.topic" />
        </el-select>
      </div>
      <p v-if="selectedTopic?.suggestion" class="suggestion">{{ selectedTopic.suggestion }}</p>

      <div class="learning-actions">
        <el-button v-if="!notesByTopic" :loading="matching" @click="loadNotes">
          {{ matchFailed ? '重试匹配笔记' : '查找相关笔记' }}
        </el-button>
        <router-link v-if="positionCode && selectedTopic" class="practice-link" :to="{
          name: 'InterviewCreate',
          query: { positionCode, practiceTopic: selectedTopic.topic.slice(0, 80) }
        }">按这个主题再练</router-link>
        <span v-else class="learning-message">此报告缺少岗位编码，仍可在创建页选择岗位后练习。</span>
      </div>

      <p v-if="matchFailed" class="learning-message" role="status">暂时无法匹配笔记，可以直接开始练习。</p>
      <template v-if="notesByTopic">
        <ul v-if="selectedNotes.length" class="matched-notes" aria-label="相关笔记">
          <li v-for="note in selectedNotes" :key="note.id">
            <router-link :to="{ name: 'KnowledgeDetail', params: { id: note.id } }">{{ note.title }}</router-link>
          </li>
        </ul>
        <p v-else class="learning-message" role="status">暂未找到这个主题的笔记，可以先参考上面的复习建议。</p>
      </template>
    </template>
    <p v-else-if="loaded" class="learning-message" role="status">本场暂未识别出具体的薄弱点，可以先查看各题反馈。</p>
    <template v-else>
      <p v-if="loadFailed" class="learning-message" role="status">暂时无法获取薄弱点，可以稍后重试。</p>
      <el-button class="analysis-button" :loading="loading" @click="loadTopics">
        {{ loadFailed ? '重试薄弱点分析' : '查看薄弱点' }}
      </el-button>
    </template>
  </section>
</template>

<script setup>
import { computed, ref } from 'vue'
import { getWeakTopics, matchKnowledgeNotes } from '../api/interview'

const props = defineProps({
  recordId: { type: [Number, String], required: true },
  positionCode: { type: String, default: '' }
})

const topics = ref([])
const selectedIndex = ref(0)
const loading = ref(false)
const loaded = ref(false)
const loadFailed = ref(false)
const matching = ref(false)
const matchFailed = ref(false)
const notesByTopic = ref(null)
const selectedTopic = computed(() => topics.value[selectedIndex.value])
const selectedNotes = computed(() => notesByTopic.value?.get(selectedTopic.value?.topic) || [])

async function loadTopics() {
  loading.value = true
  loadFailed.value = false
  try {
    const { data } = await getWeakTopics(props.recordId)
    topics.value = (data || []).filter(item => item?.topic?.trim())
    selectedIndex.value = 0
    loaded.value = true
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

async function loadNotes() {
  matching.value = true
  matchFailed.value = false
  try {
    const { data } = await matchKnowledgeNotes(props.recordId)
    notesByTopic.value = new Map((data?.weakTopics || []).map(item => [item.topic, item.matchedNotes || []]))
  } catch {
    matchFailed.value = true
  } finally {
    matching.value = false
  }
}
</script>

<style scoped>
.learning-controls, .learning-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-sm);
  margin-top: var(--space-md);
}
.learning-controls .el-select { width: min(100%, 320px); }
.suggestion { margin: var(--space-md) 0 0; overflow-wrap: anywhere; }
.learning-message { margin: var(--space-sm) 0 0; color: var(--color-text-secondary); }
.learning-actions .learning-message { margin: 0; }
.practice-link, .matched-notes a { color: var(--color-primary); text-underline-offset: 3px; }
.practice-link { font-weight: 600; }
.analysis-button, .matched-notes { margin-top: var(--space-md); }
.matched-notes { padding-inline-start: 1.25rem; }
</style>
