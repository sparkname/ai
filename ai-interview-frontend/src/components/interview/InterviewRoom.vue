<script setup lang="ts">
/**
 * InterviewRoom.vue - 重构版面试房间主容器
 * 
 * 使用 Pinia 状态管理和组合式函数重构
 * 拆分为更小的子组件，提高可维护性
 */
import { watch, onUnmounted, nextTick, ref } from 'vue'
import { useInterviewStore } from '../../stores/interview'
import { useWebSocket } from '../../composables/useWebSocket'
import { useAudioRecorder } from '../../composables/useAudioRecorder'
import { useAudioPlayer } from '../../composables/useAudioPlayer'
import { useKeyboardShortcuts } from '../../composables/useKeyboard'
import { auth } from '../../auth'
import type { InterviewStatus } from '../../types/interview'

// 子组件
import InterviewHeader from './InterviewHeader.vue'
import InterviewConfig from './InterviewConfig.vue'
import MessageList from './MessageList.vue'
import RecordButton from './RecordButton.vue'
import AudioVisualizer from './AudioVisualizer.vue'
import EvaluationResult from './EvaluationResult.vue'
import HistoryPanel from '../HistoryPanel.vue'
import LoadingOverlay from '../common/LoadingOverlay.vue'
import ErrorBoundary from '../common/ErrorBoundary.vue'

// ============== Store ==============
const store = useInterviewStore()
const showHistory = ref(false)

function openHistoryEvaluation(recordId: number) {
  showHistory.value = false
  store.showEvaluationModal(recordId)
}

// ============== WebSocket ==============
const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
const wsUrl = `${wsProtocol}//${window.location.host}/ws/interview`

const { 
  isConnected, 
  connect: wsConnect, 
  send: wsSend, 
  disconnect: wsDisconnect 
} = useWebSocket(wsUrl, {
  maxReconnectAttempts: 5,
  heartbeatInterval: 30000,
  onConnected: () => {
    store.setConnected(true)
    store.setStatus('connected')
    store.addMessage('system', '连接成功，面试官已就位')
  },
  onDisconnected: () => {
    store.setConnected(false)
    store.setStatus('idle')
    store.addMessage('system', '连接已断开')
  },
  onMessage: handleMessage,
  onBinaryMessage: handleBinaryMessage,
  onError: (err) => {
    store.addMessage('system', `连接出错: ${err}`)
  }
})

// ============== 音频录制 ==============
const { 
  isRecording, 
  analyser, 
  startRecording, 
  stopRecording 
} = useAudioRecorder({
  volumeThreshold: 30,
  silenceDuration: 1500,
  onAudioReady: (blob) => {
    wsSend(blob)
    store.setStatus('recognizing')
  },
  onSilenceDetected: () => {
    console.log('🔇 静默检测触发')
  }
})

// ============== 音频播放 ==============
const { playAudio, stopAudio } = useAudioPlayer()

// ============== 打字机效果 ==============
let typewriterTimer: number | null = null

function typewriterEffect(text: string, msgIndex: number) {
  let i = 0
  const messages = store.messages
  
  if (typewriterTimer) {
    clearInterval(typewriterTimer)
  }
  
  typewriterTimer = window.setInterval(() => {
    if (messages[msgIndex] && i < text.length) {
      messages[msgIndex].text += text.charAt(i)
      i++
    } else {
      if (typewriterTimer) {
        clearInterval(typewriterTimer)
        typewriterTimer = null
      }
    }
  }, 50)
}

// ============== 消息处理 ==============
function handleMessage(data: any) {
  console.log('📩 收到消息:', data)
  
  switch (data.type) {
    case 'connected':
      break
    case 'status':
      store.setStatus(data.status as InterviewStatus)
      break
    case 'user_text':
      store.addMessage('user', data.text)
      break
    case 'ai_text':
      // 添加空消息，然后用打字机效果填充
      store.addMessage('ai', '')
      nextTick(() => {
        typewriterEffect(data.text, store.messages.length - 1)
      })
      break
    case 'audio_end':
      store.setStatus('connected')
      break
    case 'error':
      store.addMessage('system', `错误: ${data.message}`)
      store.setStatus('connected')
      break
    case 'stopped':
      stopAudio()
      store.setStatus('connected')
      break
    case 'interview_ended':
      store.addMessage('system', data.message)
      if (data.recordId && data.evaluationPending) {
        setTimeout(() => {
          store.showEvaluationModal(data.recordId)
        }, 2000)
      }
      break
  }
}

async function handleBinaryMessage(blob: Blob) {
  try {
    await playAudio(blob)
    store.setStatus('speaking')
  } catch (error) {
    console.error('播放音频失败:', error)
  }
}

// ============== 操作函数 ==============
function connectWebSocket() {
  store.setStatus('connecting')
  
  const token = auth.getToken()
  if (!token) {
    store.addMessage('system', '未登录，无法连接')
    return
  }
  
  wsConnect(token)
}

function startInterview() {
  wsSend({
    type: 'start_interview',
    topic: store.config.topic,
    company: store.config.company,
    position: store.config.position,
    difficulty: store.config.difficulty
  })
  store.setShowConfig(false)
  store.addMessage('system', `面试开始：${store.config.company} - ${store.config.topic}`)
}

async function handleRecordStart() {
  if (isRecording.value) {
    if (store.isHandsFree) {
      stopRecording()
    }
    return
  }
  
  const success = await startRecording(store.isHandsFree)
  if (success) {
    store.setRecording(true)
    store.setStatus('recording')
  } else {
    store.addMessage('system', '请允许麦克风权限后重试')
  }
}

function handleRecordStop() {
  if (!store.isHandsFree) {
    stopRecording()
    store.setRecording(false)
  }
}

function interruptAI() {
  wsSend({ type: 'stop_playing' })
  stopAudio()
}

function disconnect() {
  wsSend({ type: 'end_interview' })
  
  setTimeout(() => {
    wsDisconnect()
    store.endInterview()
  }, 500)
}

function handleLogout() {
  disconnect()
  auth.logout()
}

function toggleHandsFree() {
  store.toggleHandsFree()
}

// ============== 键盘快捷键 ==============
useKeyboardShortcuts({
  toggleRecord: () => {
    if (store.canRecord && !store.showConfig) {
      if (isRecording.value) {
        stopRecording()
        store.setRecording(false)
      } else {
        handleRecordStart()
      }
    }
  },
  stopPlaying: () => {
    if (store.isSpeaking) {
      interruptAI()
    }
  },
  endInterview: () => {
    if (store.isConnected && !store.showConfig) {
      disconnect()
    }
  }
})

// ============== 同步状态 ==============
watch(isRecording, (val) => {
  store.setRecording(val)
  if (!val && store.status === 'recording') {
    store.setStatus('connected')
  }
})

watch(isConnected, (val) => {
  store.setConnected(val)
})

// ============== 生命周期 ==============
onUnmounted(() => {
  if (typewriterTimer) {
    clearInterval(typewriterTimer)
  }
  stopRecording()
  stopAudio()
  wsDisconnect()
})
</script>

<template>
  <ErrorBoundary>
    <div class="interview-room">
      <!-- 头部 -->
      <InterviewHeader 
        :status="store.status"
        :username="auth.state.user?.username"
        @logout="handleLogout"
        @history="showHistory = true"
      />

      <!-- 主内容区 -->
      <main class="main-content">
        <!-- 配置面板 -->
        <InterviewConfig 
          v-if="store.showConfig"
          :config="store.config"
          :is-connected="store.isConnected"
          @update:config="store.setConfig"
          @connect="connectWebSocket"
          @start="startInterview"
        />

        <!-- 对话区域 -->
        <div v-else class="chat-area">
          <MessageList :messages="store.messages" />

          <!-- 控制区 -->
          <div class="controls glass">
            <div class="visualizer-wrapper" v-if="store.isRecording">
              <AudioVisualizer :analyser="analyser" :active="store.isRecording" />
            </div>

            <!-- VAD 开关 -->
            <div 
              class="vad-toggle" 
              @click="toggleHandsFree" 
              :class="{ active: store.isHandsFree }"
            >
              <span class="vad-icon">{{ store.isHandsFree ? '⚡' : '🌙' }}</span>
              <span class="vad-text">{{ store.isHandsFree ? '自动发送' : '手动发送' }}</span>
            </div>

            <RecordButton
              :status="store.status"
              :is-recording="store.isRecording"
              :is-hands-free="store.isHandsFree"
              @record-start="handleRecordStart"
              @record-stop="handleRecordStop"
              @interrupt="interruptAI"
            />
            
            <button @click="disconnect" class="btn btn-secondary">
              结束面试
            </button>
          </div>
        </div>
      </main>

      <HistoryPanel
        :visible="showHistory"
        @close="showHistory = false"
        @view-evaluation="openHistoryEvaluation"
      />

      <!-- 评估结果弹窗 -->
      <EvaluationResult 
        v-if="store.showEvaluation && store.evaluationRecordId"
        :record-id="store.evaluationRecordId"
        :on-close="store.closeEvaluationModal"
      />

      <!-- Loading 遮罩 -->
      <LoadingOverlay 
        :loading="store.status === 'connecting'"
        message="正在连接面试官..."
      />
    </div>
  </ErrorBoundary>
</template>

<style scoped>
.interview-room {
  min-height: 100vh;
  width: 100%;
  display: flex;
  flex-direction: column;
}

/* 主内容 */
.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 2rem;
  max-width: 800px;
  width: 100%;
  margin: 0 auto;
}

/* 对话区域 */
.chat-area {
  flex: 1;
  display: flex;
  flex-direction: column;
}

/* 控制区 */
.controls {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1rem;
  padding: 1.5rem;
  border-radius: 1.5rem;
  margin-top: 1rem;
  position: relative;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  backdrop-filter: blur(10px);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.visualizer-wrapper {
  position: absolute;
  bottom: 100%;
  left: 0;
  right: 0;
  height: 80px;
  display: flex;
  justify-content: center;
  pointer-events: none;
}

.vad-toggle {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.5rem 1rem;
  background: rgba(255, 255, 255, 0.1);
  border-radius: 9999px;
  cursor: pointer;
  font-size: 0.875rem;
  color: var(--color-text-secondary, #9ca3af);
  transition: all 0.3s ease;
  user-select: none;
}

.vad-toggle.active {
  background: rgba(99, 102, 241, 0.2);
  color: var(--color-accent-primary, #6366f1);
  border: 1px solid rgba(99, 102, 241, 0.3);
}

.vad-toggle:hover {
  background: rgba(255, 255, 255, 0.15);
}

.vad-icon {
  font-size: 1rem;
}

.btn {
  padding: 0.75rem 1.5rem;
  border-radius: 0.5rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
  border: none;
}

.btn-secondary {
  background: var(--color-bg-secondary, rgba(255, 255, 255, 0.1));
  color: var(--color-text-primary, #fff);
}

.btn-secondary:hover {
  background: rgba(255, 255, 255, 0.15);
}

/* 移动端适配 */
@media (max-width: 768px) {
  .main-content {
    padding: 1rem;
  }
  
  .controls {
    padding: 1rem;
  }
}
</style>
