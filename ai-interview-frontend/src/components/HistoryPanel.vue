<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'

// Types
interface Message {
  role: 'user' | 'ai' | 'system'
  text: string
  time: string
}

interface InterviewRecord {
  id: string
  sessionId: string
  topic: string
  company: string
  messages: Message[]
  createdAt: string
  durationSeconds: number
}

// Props & Emits
const props = defineProps<{
  visible: boolean
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'replay', record: InterviewRecord): void
}>()

// State
const records = ref<InterviewRecord[]>([])
const selectedRecord = ref<InterviewRecord | null>(null)
const viewMode = ref<'list' | 'detail'>('list')

// Load history from localStorage
function loadHistory() {
  try {
    const stored = localStorage.getItem('interview_history')
    if (stored) {
      records.value = JSON.parse(stored)
    }
  } catch (error) {
    console.error('Failed to load history:', error)
  }
}

// Save history to localStorage
export function saveInterviewToHistory(record: Omit<InterviewRecord, 'id' | 'createdAt'>) {
  try {
    const stored = localStorage.getItem('interview_history')
    const history: InterviewRecord[] = stored ? JSON.parse(stored) : []
    
    const newRecord: InterviewRecord = {
      ...record,
      id: `interview_${Date.now()}`,
      createdAt: new Date().toISOString()
    }
    
    // Keep only last 10 records
    history.unshift(newRecord)
    if (history.length > 10) {
      history.pop()
    }
    
    localStorage.setItem('interview_history', JSON.stringify(history))
    return newRecord
  } catch (error) {
    console.error('Failed to save history:', error)
    return null
  }
}

// Clear all history
function clearHistory() {
  if (confirm('确定要清除所有面试历史记录吗？')) {
    localStorage.removeItem('interview_history')
    records.value = []
  }
}

// Delete single record
function deleteRecord(id: string) {
  records.value = records.value.filter(r => r.id !== id)
  localStorage.setItem('interview_history', JSON.stringify(records.value))
  if (selectedRecord.value?.id === id) {
    selectedRecord.value = null
    viewMode.value = 'list'
  }
}

// View record detail
function viewDetail(record: InterviewRecord) {
  selectedRecord.value = record
  viewMode.value = 'detail'
}

// Back to list
function backToList() {
  viewMode.value = 'list'
  selectedRecord.value = null
}

// Format duration
function formatDuration(seconds: number): string {
  const mins = Math.floor(seconds / 60)
  const secs = seconds % 60
  return `${mins}分${secs}秒`
}

// Format date
function formatDate(isoString: string): string {
  const date = new Date(isoString)
  return date.toLocaleDateString('zh-CN', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  })
}

// Computed
const sortedRecords = computed(() => {
  return [...records.value].sort((a, b) => 
    new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
  )
})

onMounted(() => {
  loadHistory()
})

// Expose for parent component
defineExpose({ loadHistory, saveInterviewToHistory })
</script>

<template>
  <Transition name="slide">
    <div v-if="visible" class="history-panel glass">
      <!-- Header -->
      <div class="panel-header">
        <button v-if="viewMode === 'detail'" @click="backToList" class="back-btn">
          ← 返回
        </button>
        <h2>{{ viewMode === 'list' ? '📚 面试历史' : '📖 面试详情' }}</h2>
        <button @click="emit('close')" class="close-btn">×</button>
      </div>

      <!-- List View -->
      <div v-if="viewMode === 'list'" class="panel-content">
        <div v-if="sortedRecords.length === 0" class="empty-state">
          <span class="empty-icon">📭</span>
          <p>暂无面试记录</p>
          <p class="empty-hint">完成一次面试后，记录将自动保存在这里</p>
        </div>

        <div v-else class="record-list">
          <div 
            v-for="record in sortedRecords" 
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
                <span class="record-count">💬 {{ record.messages.filter(m => m.role !== 'system').length }} 条对话</span>
              </div>
            </div>
            <button 
              @click.stop="deleteRecord(record.id)" 
              class="delete-btn"
              title="删除记录"
            >
              🗑️
            </button>
          </div>
        </div>

        <div v-if="sortedRecords.length > 0" class="panel-footer">
          <button @click="clearHistory" class="clear-btn">
            🧹 清除所有记录
          </button>
        </div>
      </div>

      <!-- Detail View -->
      <div v-else-if="viewMode === 'detail' && selectedRecord" class="panel-content detail-view">
        <div class="detail-header">
          <h3>{{ selectedRecord.company }} - {{ selectedRecord.topic }}</h3>
          <div class="detail-meta">
            <span>{{ formatDate(selectedRecord.createdAt) }}</span>
            <span>时长: {{ formatDuration(selectedRecord.durationSeconds) }}</span>
          </div>
        </div>

        <div class="messages-replay">
          <div 
            v-for="(msg, idx) in selectedRecord.messages" 
            :key="idx"
            class="replay-message"
            :class="msg.role"
          >
            <div class="replay-avatar">
              {{ msg.role === 'user' ? '👤' : msg.role === 'ai' ? '🤖' : 'ℹ️' }}
            </div>
            <div class="replay-content">
              <div class="replay-text">{{ msg.text }}</div>
              <div class="replay-time">{{ msg.time }}</div>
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

/* Empty State */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  text-align: center;
  color: var(--color-text-muted);
}

.empty-icon {
  font-size: 4rem;
  margin-bottom: var(--spacing-md);
}

.empty-hint {
  font-size: 0.875rem;
  margin-top: var(--spacing-sm);
}

/* Record List */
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

.delete-btn {
  background: none;
  border: none;
  font-size: 1rem;
  cursor: pointer;
  opacity: 0.5;
  transition: opacity 0.2s;
  padding: var(--spacing-xs);
}

.delete-btn:hover {
  opacity: 1;
}

/* Footer */
.panel-footer {
  padding: var(--spacing-md) 0;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
  margin-top: var(--spacing-md);
}

.clear-btn {
  width: 100%;
  padding: var(--spacing-sm) var(--spacing-md);
  background: rgba(239, 68, 68, 0.1);
  border: 1px solid rgba(239, 68, 68, 0.3);
  border-radius: var(--radius-md);
  color: #ef4444;
  cursor: pointer;
  font-size: 0.875rem;
  transition: all 0.2s;
}

.clear-btn:hover {
  background: rgba(239, 68, 68, 0.2);
}

/* Detail View */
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
  gap: var(--spacing-md);
  font-size: 0.75rem;
  color: var(--color-text-muted);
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

.replay-message.system .replay-content {
  background: transparent;
  text-align: center;
}

.replay-message.system .replay-avatar {
  display: none;
}

.replay-text {
  font-size: 0.875rem;
  line-height: 1.5;
}

.replay-message.system .replay-text {
  color: var(--color-text-muted);
  font-size: 0.75rem;
}

.replay-time {
  font-size: 0.625rem;
  color: var(--color-text-muted);
  margin-top: var(--spacing-xs);
}

/* Slide Animation */
.slide-enter-active,
.slide-leave-active {
  transition: transform 0.3s ease, opacity 0.3s ease;
}

.slide-enter-from,
.slide-leave-to {
  transform: translateX(100%);
  opacity: 0;
}
</style>
