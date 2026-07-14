<template>
  <div class="history-page">
    <NavBar />
    <div class="page-container">
      <div class="page-header">
        <h1>面试历史</h1>
        <p>查看过往的模拟面试记录与报告</p>
      </div>

      <div class="card" v-if="records.length">
        <el-table :data="records" stripe>
          <el-table-column prop="position" label="岗位" />
          <el-table-column prop="company" label="公司">
            <template #default="{ row }">{{ row.company || '-' }}</template>
          </el-table-column>
          <el-table-column prop="difficulty" label="难度" width="80" align="center" />
          <el-table-column prop="questionCount" label="题数" width="60" align="center" />
          <el-table-column prop="totalScore" label="得分" width="80" align="center">
            <template #default="{ row }">
              <span :class="scoreClass(row.totalScore)">{{ row.totalScore ?? '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.status === 'COMPLETED'" type="success" size="small">已完成</el-tag>
              <el-tag v-else type="warning" size="small">进行中</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="时间" width="170">
            <template #default="{ row }">{{ row.createdAt?.substring(0, 16) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="160" align="center">
            <template #default="{ row }">
              <el-button size="small" type="primary" text
                         @click="$router.push(row.status === 'COMPLETED'
                           ? `/interview/${row.id}/report`
                           : `/interview/${row.id}`)">
                {{ row.status === 'COMPLETED' ? '查看报告' : '继续答题' }}
              </el-button>
              <el-button size="small" type="danger" text @click="handleDelete(row.id)">
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination v-if="total > size" style="margin-top:16px;justify-content:center"
                       :current-page="page" :page-size="size" :total="total"
                       layout="prev, pager, next" @current-change="loadData" />
      </div>

      <el-empty v-else description="还没有面试记录">
        <el-button type="primary" @click="$router.push('/interview/create')">开始第一次面试</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import NavBar from '../components/NavBar.vue'
import { getInterviewHistory, deleteInterview } from '../api/interview'

const records = ref([])
const page = ref(1)
const size = 10
const total = ref(0)

onMounted(() => loadData())

async function loadData(p) {
  if (p) page.value = p
  try {
    const res = await getInterviewHistory(page.value, size)
    records.value = res.data.records || []
    total.value = res.data.total || 0
  } catch { /* handled */ }
}

async function handleDelete(id) {
  try {
    await ElMessageBox.confirm('确定删除该面试记录吗？', '提示', { type: 'warning' })
    await deleteInterview(id)
    loadData()
  } catch { /* cancelled */ }
}

function scoreClass(s) {
  if (!s) return ''
  if (s >= 80) return 'score-high'
  if (s >= 60) return 'score-mid'
  return 'score-low'
}
</script>

<style scoped>
.history-page { min-height: 100vh; background: var(--color-bg); }
</style>
