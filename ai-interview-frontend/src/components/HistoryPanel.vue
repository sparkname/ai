<script setup lang="ts">
import { ref, watch } from 'vue'
import { api } from '../api'
import { auth } from '../auth'

interface HistorySummary {
  id: number
  topic: string
  company: string
  position?: string
  createdAt: string
  status: string
  durationSeconds?: number
  overallScore?: number
}

interface HistoryMessage {
  id: number
  role: string
  content: string
  createdAt?: string
}

interface HistoryDetail {
  id: number
  topic: string
  company: string
  position?: string
  difficulty?: string
  status: string
  durationSeconds?: number
  createdAt: string
  evaluationStatus?: string
  evaluationError?: string
  messages: HistoryMessage[]
}

const props = defineProps<{
  visible: boolean
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'view-evaluation', recordId: number): void
}>()

const records = ref<HistorySummary[]>([])
const selectedRecord = ref<HistoryDetail | null>(null)
const viewMode = ref<'list' | 'detail'>('list')
const loading = ref(false)
const error = ref('')

async function loadHistory() {
  const token = auth.getToken()
  if (!token) {
    error.value = '请先登录后再查看历史记录'
    return
  }

  loading.value = true
  error.value = ''
  try {
    records.value = await api.getMyInterviews(token)
  } catch (err: any) {
    error.value = err.message || '获取面试记录失败'
  } finally {
    loading.value = false
  }
}

async function viewDetail(record: HistorySummary) {
  const token = auth.getToken()
  if (!token) {
    error.value = '请先登录后再查看历史记录'
    return
  }

  loading.value = true
  error.value = ''
  try {
    selectedRecord.value = await api.getInterview(record.id, token)
    viewMode.value = 'detail'
  } catch (err: any) {
    error.value = err.message || '获取面试详情失败'
  } finally {
    loading.value = false
  }
}

function backToList() {
  viewMode.value = 'list'
  selectedRecord.value = null
}

function formatDuration(seconds?: number): string {
  const value = Math.max(0, seconds || 0)
  const mins = Math.floor(value / 60)
  const secs = value % 60
  return `${mins}分${secs}秒`
}

function formatDate(isoString: string): string {
  const date = new Date(isoString)
  return date.toLocaleDateString('zh-CN', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  })
}

function roleLabel(role: string): string {
  if (role === 'USER' || role === 'user') return 'user'
  if (role === 'ASSISTANT' || role === 'ai') return 'ai'
  return 'system'
}

watch(() => props.visible, (visible) => {
  if (visible) {
    viewMode.value = 'list'
    selectedRecord.value = null
    loadHistory()
  }
})
</script>

<template>
  <Transition name="slide">
    <div v-if="visible" class="history-panel glass">
      <div class="panel-header">
        <button v-if="viewMode === 'detail'" @click="backToList" class="back-btn">
          ← 返回
        </button>
        <h2>{{ viewMode === 'list' ? '📚 面试历史' : '📖 面试详情' }}</h2>
        <button @click="emit('close')" class="close-btn">×</button>
      </div>

      <div v-if="viewMode === 'list'" class="panel-content">
        <div v-if="loading" class="empty-state">
          <p>正在加载面试记录...</p>
        </div>
        <div v-else-if="error" class="empty-state">
          <p>{{ error }}</p>
          <button class="btn btn-primary" @click="loadHistory">重试</button>
        </div>
        <div v-else-if="records.length === 0" class="empty-state">
          <span class="empty-icon">📭</span>
          <p>暂无面试记录</p>
          <p class="empty-hint">完成一次面试后，记录会保存在服务器，换设备登录后仍可查看</p>
        </div>

        <div v-else class="record-list">
          <div
            v-for="record in records"
            :key="record.id"
            class="record-card"
            @click="viewDetail(record)"
          >
            <div class="record-main">
              <div class="record-header">
                <span class="record-company">{{ record.company }}</span>
                <span class="record-topic">{{ record.topic }}</span>
              </div>
              <div class="record-meta">
                <span class="record-date">{{ formatDate(record.createdAt) }}</span>
                <span class="record-duration">⏱️ {{ formatDuration(record.durationSeconds) }}</span>
                <span v-if="record.overallScore != null" class="record-count">得分 {{ record.overallScore }}</span>
                <span v-else class="record-count">{{ record.status === 'COMPLETED' ? '已结束' : '进行中' }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div v-else-if="viewMode === 'detail' && selectedRecord" class="panel-content detail-view">
        <div class="detail-header">
          <h3>{{ selectedRecord.company }} - {{ selectedRecord.topic }}</h3>
          <div class="detail-meta">
            <span>{{ formatDate(selectedRecord.createdAt) }}</span>
            <span>时长: {{ formatDuration(selectedRecord.durationSeconds) }}</span>
            <span v-if="selectedRecord.position">职位: {{ selectedRecord.position }}</span>
          </div>
          <p v-if="selectedRecord.evaluationStatus === 'FAILED'" class="eval-error">
            {{ selectedRecord.evaluationError || '评估生成失败' }}
          </p>
          <button
            v-if="selectedRecord.status === 'COMPLETED'"
            class="btn btn-primary eval-btn"
            @click="emit('view-evaluation', selectedRecord.id)"
          >
            查看评估
          </button>
        </div>

        <div class="messages-replay">
          <div
            v-for="msg in selectedRecord.messages"
            :key="msg.id"
            class="replay-message"
            :class="roleLabel(msg.role)"
          >
            <div class="replay-avatar">
              {{ roleLabel(msg.role) === 'user' ? '👤' : roleLabel(msg.role) === 'ai' ? '🤖' : 'ℹ️' }}
            </div>
            <div class="replay-content">
              <div class="replay-text">{{ msg.content }}</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </Transition>
</template>

<style scoped>
.history-panel {
  position: fixed;
  top: 0;
  right: 0;
  width: 400px;
  max-width: 90vw;
  height: 100vh;
  display: flex;
  flex-direction: column;
  z-index: 1000;
  border-left: 1px solid rgba(255, 255, 255, 0.1);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--spacing-md) var(--spacing-lg);
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.panel-header h2 {
  flex: 1;
  text-align: center;
  font-size: 1.125rem;
  margin: 0;
}

.close-btn,
.back-btn {
  background: none;
  border: none;
  color: var(--color-text-secondary);
  font-size: 1.5rem;
  cursor: pointer;
  padding: var(--spacing-xs);
  transition: color 0.2s;
}

.close-btn:hover,
.back-btn:hover {
  color: var(--color-text-primary);
}

.back-btn {
  font-size: 1rem;
}

.panel-content {
  flex: 1;
  overflow-y: auto;
  padding: var(--spacing-md);
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  text-align: center;
  color: var(--color-text-muted);
  gap: 0.75rem;
}

.empty-icon {
  font-size: 4rem;
  margin-bottom: var(--spacing-md);
}

.empty-hint {
  font-size: 0.875rem;
  margin-top: var(--spacing-sm);
}

.record-list {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-md);
}

.record-card {
  display: flex;
  align-items: center;
  gap: var(--spacing-md);
  padding: var(--spacing-md);
  background: rgba(255, 255, 255, 0.05);
  border-radius: var(--radius-md);
  cursor: pointer;
  transition: all 0.2s;
  border: 1px solid transparent;
}

.record-card:hover {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(99, 102, 241, 0.3);
  transform: translateX(-4px);
}

.record-main {
  flex: 1;
}

.record-header {
  display: flex;
  align-items: center;
  gap: var(--spacing-sm);
  margin-bottom: var(--spacing-xs);
}

.record-company {
  font-weight: 600;
  color: var(--color-accent-primary);
}

.record-topic {
  font-size: 0.875rem;
  color: var(--color-text-secondary);
}

.record-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-sm);
  font-size: 0.75rem;
  color: var(--color-text-muted);
}

.detail-view {
  padding: 0;
}

.detail-header {
  padding: var(--spacing-md);
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  position: sticky;
  top: 0;
  background: var(--color-bg-secondary);
}

.detail-header h3 {
  margin: 0 0 var(--spacing-xs);
  font-size: 1rem;
}

.detail-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--spacing-md);
  font-size: 0.75rem;
  color: var(--color-text-muted);
}

.eval-error {
  margin-top: 0.75rem;
  color: #f87171;
  font-size: 0.875rem;
}

.eval-btn {
  margin-top: 0.75rem;
}

.messages-replay {
  padding: var(--spacing-md);
  display: flex;
  flex-direction: column;
  gap: var(--spacing-md);
}

.replay-message {
  display: flex;
  gap: var(--spacing-sm);
  max-width: 90%;
}

.replay-message.user {
  flex-direction: row-reverse;
  align-self: flex-end;
}

.replay-message.system {
  align-self: center;
  max-width: 100%;
}

.replay-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 1rem;
  flex-shrink: 0;
}

.replay-content {
  background: rgba(255, 255, 255, 0.05);
  padding: var(--spacing-sm) var(--spacing-md);
  border-radius: var(--radius-md);
}

.replay-message.user .replay-content {
  background: linear-gradient(135deg, rgba(99, 102, 241, 0.3), rgba(139, 92, 246, 0.3));
}

.replay-text {
  font-size: 0.875rem;
  line-height: 1.5;
}

.slide-enter-active,
.slide-leave-active {
  transition: transform 0.3s ease, opacity 0.3s ease;
}

.slide-enter-from,
.slide-leave-to {
  transform: translateX(100%);
  opacity: 0;
}

.btn {
  padding: 0.5rem 1rem;
  border: none;
  border-radius: 0.5rem;
  cursor: pointer;
}

.btn-primary {
  background: #6366f1;
  color: white;
}
</style>
