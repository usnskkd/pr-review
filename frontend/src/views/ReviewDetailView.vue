<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, CopyDocument, Refresh } from '@element-plus/icons-vue'
import { getReviewTask } from '../api'
import type { ChangedFile, ReviewDetail, ReviewFinding, RiskLevel, Severity } from '../types'

const route = useRoute()
const router = useRouter()
const detail = ref<ReviewDetail | null>(null)
const loading = ref(false)
const selectedFileId = ref<number | null>(null)
let timer: number | undefined

const selectedFile = computed(() => {
  if (!detail.value) return null
  return detail.value.files.find((file) => file.id === selectedFileId.value) || detail.value.files[0] || null
})

const visibleFindings = computed(() => {
  if (!detail.value) return []
  const filePath = selectedFile.value?.filePath
  return detail.value.findings.filter((finding) => !finding.filePath || finding.filePath === filePath)
})

const diffLines = computed(() => {
  const patch = selectedFile.value?.patch
  if (!patch) return ['No patch available for this file.']
  return patch.split('\n')
})

async function loadDetail() {
  loading.value = true
  try {
    detail.value = await getReviewTask(String(route.params.id))
    if (!selectedFileId.value && detail.value.files.length > 0) {
      selectedFileId.value = detail.value.files[0].id
    }
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.message || '加载分析结果失败')
  } finally {
    loading.value = false
  }
}

function startPolling() {
  stopPolling()
  timer = window.setInterval(async () => {
    await loadDetail()
    const status = detail.value?.task.status
    if (status === 'COMPLETED' || status === 'FAILED') {
      stopPolling()
    }
  }, 2500)
}

function stopPolling() {
  if (timer) {
    window.clearInterval(timer)
    timer = undefined
  }
}

function riskType(risk?: RiskLevel) {
  if (risk === 'HIGH') return 'danger'
  if (risk === 'MEDIUM') return 'warning'
  return 'success'
}

function severityType(severity?: Severity) {
  if (severity === 'P0' || severity === 'P1') return 'danger'
  if (severity === 'P2') return 'warning'
  return 'info'
}

function lineClass(line: string) {
  if (line.startsWith('+') && !line.startsWith('+++')) return 'diff-add'
  if (line.startsWith('-') && !line.startsWith('---')) return 'diff-del'
  if (line.startsWith('@@')) return 'diff-hunk'
  return 'diff-context'
}

function findingText(finding: ReviewFinding) {
  const location = finding.filePath
    ? `${finding.filePath}${finding.lineNumber ? `:${finding.lineNumber}` : ''}`
    : 'PR overall'

  return `[${finding.severity || 'P2'}] ${finding.title || 'Review 建议'}

位置：${location}
置信度：${finding.confidence || 'MEDIUM'}
类别：${finding.category || 'MAINTAINABILITY'}

问题：
${finding.description || ''}

建议：
${finding.suggestion || ''}`
}

async function copyFinding(finding: ReviewFinding) {
  await navigator.clipboard.writeText(findingText(finding))
  ElMessage.success('已复制 Review 建议')
}

watch(
  () => detail.value?.task.status,
  (status) => {
    if (status === 'PENDING' || status === 'RUNNING') {
      startPolling()
    }
  }
)

onMounted(async () => {
  await loadDetail()
  const status = detail.value?.task.status
  if (status === 'PENDING' || status === 'RUNNING') {
    startPolling()
  }
})

onUnmounted(stopPolling)
</script>

<template>
  <main class="review-page">
    <header class="review-header">
      <el-button :icon="ArrowLeft" circle @click="router.push('/')" />
      <div class="review-heading">
        <span class="repo-name">
          {{ detail?.task.repoOwner }}/{{ detail?.task.repoName }} #{{ detail?.task.prNumber }}
        </span>
        <h1>{{ detail?.task.title || 'PR 分析任务' }}</h1>
      </div>
      <el-button :icon="Refresh" :loading="loading" @click="loadDetail">
        刷新
      </el-button>
    </header>

    <el-alert
      v-if="detail?.task.status === 'FAILED'"
      type="error"
      show-icon
      :closable="false"
      :title="detail.task.errorMessage || '分析失败'"
    />

    <section class="summary-band">
      <div>
        <span class="summary-label">状态</span>
        <el-tag :type="detail?.task.status === 'COMPLETED' ? 'success' : detail?.task.status === 'FAILED' ? 'danger' : 'warning'">
          {{ detail?.task.status || 'LOADING' }}
        </el-tag>
      </div>
      <div>
        <span class="summary-label">风险</span>
        <el-tag :type="riskType(detail?.task.riskLevel)">
          {{ detail?.task.riskLevel || 'PENDING' }}
        </el-tag>
      </div>
      <div>
        <span class="summary-label">文件</span>
        <strong>{{ detail?.task.changedFileCount || detail?.files.length || 0 }}</strong>
      </div>
      <div>
        <span class="summary-label">变更</span>
        <strong>+{{ detail?.task.additions || 0 }} / -{{ detail?.task.deletions || 0 }}</strong>
      </div>
    </section>

    <section class="summary-text">
      <h2>PR 变更总结</h2>
      <p>{{ detail?.task.summary || '分析任务正在运行，稍后会展示 PR 总结、风险区域和 Review 建议。' }}</p>
    </section>

    <section class="review-grid">
      <aside class="file-pane">
        <h2>变更文件</h2>
        <el-skeleton v-if="!detail" :rows="8" animated />
        <button
          v-for="file in detail?.files"
          v-else
          :key="file.id"
          class="file-item"
          :class="{ active: file.id === selectedFile?.id }"
          @click="selectedFileId = file.id"
        >
          <span class="file-path">{{ file.filePath }}</span>
          <span class="file-meta">
            <el-tag :type="riskType(file.riskLevel)" size="small">{{ file.riskLevel || 'LOW' }}</el-tag>
            <span>+{{ file.additions || 0 }} / -{{ file.deletions || 0 }}</span>
          </span>
        </button>
      </aside>

      <section class="diff-pane">
        <div class="pane-title">
          <h2>{{ selectedFile?.filePath || 'Diff' }}</h2>
          <el-tag v-if="selectedFile" :type="riskType(selectedFile.riskLevel)">
            {{ selectedFile.riskLevel || 'LOW' }}
          </el-tag>
        </div>
        <pre class="diff-view"><span
          v-for="(line, index) in diffLines"
          :key="index"
          :class="lineClass(line)"
        >{{ line || ' ' }}</span></pre>
      </section>

      <aside class="finding-pane">
        <h2>Review 建议</h2>
        <el-empty v-if="visibleFindings.length === 0" description="当前文件暂无建议" />
        <article
          v-for="finding in visibleFindings"
          :key="finding.id"
          class="finding-card"
        >
          <div class="finding-head">
            <el-tag :type="severityType(finding.severity)" size="small">
              {{ finding.severity || 'P2' }}
            </el-tag>
            <strong>{{ finding.title }}</strong>
            <el-button :icon="CopyDocument" circle text @click="copyFinding(finding)" />
          </div>
          <p class="finding-location">
            {{ finding.filePath || '整体建议' }}{{ finding.lineNumber ? `:${finding.lineNumber}` : '' }}
          </p>
          <p>{{ finding.description }}</p>
          <p class="suggestion">{{ finding.suggestion }}</p>
          <div class="finding-foot">
            <el-tag size="small">{{ finding.category }}</el-tag>
            <el-tag size="small" type="info">Confidence {{ finding.confidence }}</el-tag>
          </div>
        </article>
      </aside>
    </section>
  </main>
</template>
