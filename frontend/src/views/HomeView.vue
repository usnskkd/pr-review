<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Cpu, Link, Refresh, VideoPlay } from '@element-plus/icons-vue'
import { createReviewTask, listReviewTasks } from '../api'
import type { ReviewTask } from '../types'

const router = useRouter()
const loading = ref(false)
const recentLoading = ref(false)
const recentTasks = ref<ReviewTask[]>([])

const form = reactive({
  prUrl: '',
  githubToken: ''
})

async function submit() {
  if (!form.prUrl.trim()) {
    ElMessage.warning('请先输入 GitHub PR URL')
    return
  }

  loading.value = true
  try {
    const task = await createReviewTask({
      prUrl: form.prUrl.trim(),
      githubToken: form.githubToken.trim() || undefined
    })
    await router.push(`/reviews/${task.id}`)
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.message || '创建分析任务失败')
  } finally {
    loading.value = false
  }
}

async function loadRecent() {
  recentLoading.value = true
  try {
    recentTasks.value = await listReviewTasks()
  } catch {
    recentTasks.value = []
  } finally {
    recentLoading.value = false
  }
}

function statusType(status: ReviewTask['status']) {
  if (status === 'COMPLETED') return 'success'
  if (status === 'FAILED') return 'danger'
  if (status === 'RUNNING') return 'warning'
  return 'info'
}

onMounted(loadRecent)
</script>

<template>
  <main class="app-shell">
    <section class="workbench">
      <div class="workbench-main">
        <div class="brand-line">
          <el-icon><Cpu /></el-icon>
          <span>AI PR Review Assistant</span>
        </div>

        <h1>用 AI 快速读懂 Pull Request，先抓风险，再写建议</h1>

        <div class="input-panel">
          <el-form label-position="top" @submit.prevent="submit">
            <el-form-item label="GitHub PR URL">
              <el-input
                v-model="form.prUrl"
                size="large"
                clearable
                placeholder="https://github.com/org/repo/pull/123"
              >
                <template #prefix>
                  <el-icon><Link /></el-icon>
                </template>
              </el-input>
            </el-form-item>

            <el-form-item label="GitHub Token">
              <el-input
                v-model="form.githubToken"
                size="large"
                type="password"
                show-password
                placeholder="私有仓库或更高限额时填写，可留空"
              />
            </el-form-item>

            <el-button
              type="primary"
              size="large"
              :icon="VideoPlay"
              :loading="loading"
              @click="submit"
            >
              开始分析
            </el-button>
          </el-form>
        </div>
      </div>

      <aside class="recent-panel">
        <div class="panel-title">
          <span>最近分析</span>
          <el-button :icon="Refresh" circle text @click="loadRecent" />
        </div>

        <el-skeleton v-if="recentLoading" :rows="5" animated />
        <el-empty v-else-if="recentTasks.length === 0" description="暂无分析记录" />

        <div v-else class="recent-list">
          <button
            v-for="task in recentTasks"
            :key="task.id"
            class="recent-item"
            @click="router.push(`/reviews/${task.id}`)"
          >
            <span class="recent-name">
              {{ task.repoOwner }}/{{ task.repoName }} #{{ task.prNumber }}
            </span>
            <span class="recent-title">{{ task.title || task.prUrl }}</span>
            <el-tag :type="statusType(task.status)" size="small">
              {{ task.status }}
            </el-tag>
          </button>
        </div>
      </aside>
    </section>
  </main>
</template>
