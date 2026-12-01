<template>
  <main class="page-container report-page">
    <header class="page-header">
      <div>
        <h1>面试报告</h1>
        <p v-if="detail.recordId">{{ [detail.position, detail.company, jobTypes[detail.jobType], detail.startedAt?.slice(0, 10)].filter(Boolean).join(' · ') }}</p>
      </div>
      <router-link class="studio-action" to="/interview/history"><el-icon><Clock /></el-icon> 练习记录</router-link>
    </header>

    <div v-if="loading" class="card" aria-busy="true"><el-skeleton :rows="6" animated /></div>
    <section v-else-if="loadFailed" class="card report-message" role="alert">
      <div><h2>暂时无法加载报告</h2><p>重试可以重新读取当前面试记录。</p></div>
      <el-button @click="loadReport">重新加载</el-button>
    </section>

    <template v-else-if="detail.recordId">
      <section class="report-overview">
        <div class="report-score">
          <span>面试得分</span>
          <strong>{{ detail.avgScore ?? '—' }}<small v-if="detail.avgScore != null"> / 100</small></strong>
          <span v-if="detail.avgScore != null">{{ levelText }}</span>
        </div>
        <div class="report-facts">
          <dl>
            <div><dt>面试状态</dt><dd><el-tag :type="interviewStatusType(detail.status)" round>{{ interviewStatusLabel(detail.status) }}</el-tag></dd></div>
            <div><dt>已作答</dt><dd>{{ detail.answeredCount ?? 0 }} / {{ detail.questionCount ?? 0 }} 题</dd></div>
            <div><dt>练习模式</dt><dd>{{ detail.mode === 'AGENT' ? 'AI 自主面试' : '固定流程' }}</dd></div>
          </dl>
          <p v-if="detail.practiceTopic"><strong>专项主题</strong> {{ detail.practiceTopic }}</p>
        </div>
      </section>

      <div class="report-grid">
        <div class="report-main">
          <section class="card" v-if="detail.report">
            <h2 class="report-section-title"><el-icon><Document /></el-icon> 总体反馈</h2>
            <div class="ai-content report-markdown" v-html="renderedReport"></div>
          </section>
          <section v-else class="card report-message">
            <div>
              <h2>{{ detail.status === 'IN_PROGRESS' ? '面试尚未结束' : '这场练习暂无综合报告' }}</h2>
              <p>{{ detail.status === 'IN_PROGRESS' ? '继续答题后，可以生成面试报告。' : '如果有已保存的答题反馈，可以在下方查看。' }}</p>
            </div>
            <router-link v-if="detail.status === 'IN_PROGRESS'" class="studio-action studio-action-primary" :to="interviewRoomLink(detail)">返回答题</router-link>
          </section>

          <section class="card" v-if="detail.questions?.length">
            <h2 class="report-section-title"><el-icon><List /></el-icon> 逐题复盘</h2>
            <details v-for="(question, index) in detail.questions" :key="question.questionId" class="question-review">
              <summary>
                <span class="question-order">{{ question.order ?? index + 1 }}</span>
                <span class="question-review-title"><strong>{{ question.question }}</strong><span>{{ typeLabel(question.type) }}<template v-if="question.knowledgePoint"> · {{ question.knowledgePoint }}</template></span></span>
                <span :class="scoreClass(question.score)">{{ question.score == null ? '未评分' : question.score + ' 分' }}</span>
                <el-icon><ArrowDown /></el-icon>
              </summary>
              <div class="question-review-detail">
                <section v-if="question.userAnswer"><h3>你的回答</h3><p class="ai-content">{{ question.userAnswer }}</p></section>
                <section v-if="question.dimensions?.length">
                  <h3>评分维度</h3>
                  <dl class="dimension-list">
                    <div v-for="item in question.dimensions" :key="item.key">
                      <dt>{{ item.label }}</dt>
                      <dd>{{ item.score }} / {{ item.max }}</dd>
                    </div>
                  </dl>
                </section>
                <section v-if="question.feedback"><h3>评分反馈</h3><p class="ai-content">{{ question.feedback }}</p></section>
                <div v-if="question.referenceBasis" class="review-basis"><el-icon><Reading /></el-icon><span>反馈注明的依据 · {{ question.referenceBasis }}</span></div>
                <details v-if="question.referenceDigest" class="review-source">
                  <summary>查看评分时使用的公开资料</summary>
                  <p class="ai-content">{{ question.referenceDigest }}</p>
                </details>
                <section v-if="question.supplement"><h3>补充知识点</h3><p class="ai-content">{{ question.supplement }}</p></section>
                <section v-if="parseFollowUps(question.followUps).length">
                  <h3>追问记录</h3>
                  <article v-for="(followUp, order) in parseFollowUps(question.followUps)" :key="order" class="review-follow-up">
                    <strong>{{ followUp.question }}</strong>
                    <p>{{ followUp.answer || '未回答' }}</p>
                    <p v-if="followUp.score != null">得分 {{ followUp.score }} 分</p>
                    <p v-if="followUp.feedback" class="ai-content">{{ followUp.feedback }}</p>
                  </article>
                </section>
                <p v-if="!question.userAnswer && !question.feedback" class="review-empty">这道题暂时没有答题反馈。</p>
              </div>
            </details>
          </section>
        </div>
        <aside>
          <ReportLearning v-if="detail.status === 'COMPLETED' && detail.answeredCount > 0"
            :key="detail.recordId" :record-id="detail.recordId" :position-code="detail.positionCode" />
          <section class="card report-next">
            <h2>下一场练习</h2>
            <p>选同一岗位继续练，积累可比较的记录。</p>
            <router-link class="studio-action studio-action-primary" :to="{ name: 'InterviewCreate', query: detail.positionCode ? { positionCode: detail.positionCode } : {} }">再练一次</router-link>
          </section>
        </aside>
      </div>
    </template>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getInterviewDetail } from '../api/interview'
import { renderMarkdown } from '../utils/markdown'
import { interviewRoomLink, interviewStatusLabel, interviewStatusType } from '../utils/interviewRecord'
import ReportLearning from '../components/ReportLearning.vue'

const route = useRoute()
const detail = ref({})
const loading = ref(true)
const loadFailed = ref(false)
const jobTypes = { DAILY_INTERN: '日常实习', TRANSFER_INTERN: '转正实习', FULLTIME: '全职' }
const questionTypes = {
  RESUME_DEEP_DIVE: '简历深挖', JD_GAP: '岗位考点', TECH_BASIC: '技术基础', BASIC: '基础知识',
  PROJECT: '项目经验', SCENARIO: '场景题', BEHAVIOR: '行为面试'
}

const renderedReport = computed(() => detail.value.report ? renderMarkdown(detail.value.report) : '')
const levelText = computed(() => {
  const score = detail.value.avgScore
  if (score >= 85) return '优秀'
  if (score >= 70) return '良好'
  if (score >= 60) return '一般'
  return '需加强'
})

onMounted(loadReport)

async function loadReport() {
  loading.value = true
  loadFailed.value = false
  try {
    detail.value = (await getInterviewDetail(route.params.id)).data
    loadFailed.value = !detail.value?.recordId
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

function parseFollowUps(value) {
  if (!value) return []
  try {
    const result = JSON.parse(value)
    return Array.isArray(result) ? result : []
  } catch {
    return []
  }
}

function typeLabel(type) {
  return questionTypes[type] || type || '面试题'
}

function scoreClass(score) {
  if (score == null) return ''
  if (score >= 80) return 'score-high'
  if (score >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.report-overview {
  display: grid; grid-template-columns: minmax(155px, .62fr) minmax(0, 1.4fr); gap: 13px;
  margin-bottom: 15px; border-radius: 18px; overflow: hidden; border: 1px solid #e6ddfa; background: #f2ecff;
}
.report-score { display: grid; align-content: center; padding: 21px clamp(15px, 3vw, 32px); }
.report-score > span { color: #5a488b; font-size: 13px; font-weight: 650; }
.report-score > strong { margin: 3px 0; color: #302253; font-size: clamp(28px, 6vw, 46px); line-height: 1.1; }
.report-score > strong small { font-size: 14px; }
.report-facts { padding: 21px 23px 21px 0; align-content: center; }
.report-facts dl { display: flex; flex-wrap: wrap; gap: 15px 24px; }
.report-facts dt { color: #5a488b; font-size: 13px; }
.report-facts dd { margin-top: 5px; font-weight: 650; }
.report-facts p { margin-top: 11px; overflow-wrap: anywhere; }
.report-facts p strong { margin-right: 6px; }
.report-grid { display: grid; grid-template-columns: minmax(0, 1.8fr) minmax(254px, 1fr); gap: 15px; align-items: start; }
.report-section-title { display: flex; align-items: center; gap: 8px; font-size: 17px; margin-bottom: 14px; }
.report-section-title .el-icon, .review-basis .el-icon { color: var(--color-primary); }
.report-markdown { white-space: normal; }
.report-markdown :deep(h1) { font-size: 20px; }
.report-markdown :deep(table) { display: block; overflow-x: auto; border-collapse: collapse; }
.report-markdown :deep(td), .report-markdown :deep(th) { padding: 6px 9px; border: 1px solid var(--color-border); }
.report-next h2, .report-message h2 { font-size: 17px; }
.report-next p, .report-message p { margin: 6px 0 10px; color: var(--color-text-secondary); }
.report-message { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; }
.question-review { border-top: 1px solid var(--color-border); }
.question-review summary {
  display: grid; grid-template-columns: auto minmax(0, 1fr) auto auto; align-items: start; gap: 8px;
  padding: 12px 0; cursor: pointer; list-style: none;
}
.question-review summary::-webkit-details-marker { display: none; }
.question-review summary .el-icon { margin-top: 4px; color: var(--color-text-secondary); }
.question-review[open] summary .el-icon { transform: rotate(180deg); }
.question-review-title { display: grid; gap: 2px; overflow-wrap: anywhere; }
.question-review-title > span, .review-empty { color: var(--color-text-secondary); font-size: 13px; }
.question-order { display: grid; width: 26px; height: 26px; place-items: center; border-radius: 8px; background: var(--color-primary-light); color: var(--color-primary); font-size: 13px; font-weight: 700; }
.question-review-detail { padding: 4px 0 16px 34px; }
.question-review-detail h3 { margin-bottom: 5px; font-size: 14px; }
.question-review-detail > section + section { margin-top: 13px; }
.dimension-list { display: grid; grid-template-columns: repeat(auto-fit, minmax(108px, 1fr)); gap: 8px; }
.dimension-list > div { padding: 9px; background: #f6f3fc; border-radius: 9px; }
.dimension-list dd { margin-top: 3px; color: var(--color-primary); font-weight: 700; }
.review-basis { display: flex; align-items: center; gap: 7px; margin: 9px 0 12px; padding: 8px 9px; background: #f6f3fc; border-radius: 8px; overflow-wrap: anywhere; }
.review-source { margin: 8px 0 12px; padding: 9px 11px; background: #f6f3fc; border-radius: 8px; }
.review-source summary { display: list-item; padding: 0; color: var(--color-primary); font-weight: 650; }
.review-source p { margin-top: 7px; }
.review-follow-up { margin-bottom: 7px; padding: 8px 9px; border: 1px solid var(--color-border); border-radius: 8px; }
@media (max-width: 1150px) and (min-width: 776px), (max-width: 700px) {
  .report-grid { grid-template-columns: minmax(0, 1fr); gap: 0; }
}
@media (max-width: 460px) {
  .report-overview { grid-template-columns: minmax(0, 1fr); gap: 0; }
  .report-facts { padding: 0 15px 15px; }
  .question-review-detail { padding-left: 0; }
}
</style>
