<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { auth } from '../../auth'
import { api } from '../../api'

// Props
const props = defineProps<{
  recordId: number
  onClose?: () => void
}>()

// 评估数据结构
interface Evaluation {
  id: number
  recordId: number
  overallScore: number
  technicalScore: number
  communicationScore: number
  problemSolvingScore: number
  strengths: string
  weaknesses: string
  suggestions: string
  detailedFeedback: string
  scoreLevel: string
  topic: string
  company: string
  position: string
  durationSeconds: number
  createdAt: string
}

const evaluation = ref<Evaluation | null>(null)
const loading = ref(true)
const error = ref('')
const pollingCount = ref(0)
const maxPolling = 20

async function fetchEvaluation() {
  const token = auth.getToken()
  if (!token) {
    error.value = '请先登录'
    loading.value = false
    return
  }

  loading.value = true
  error.value = ''

  try {
    const response = await fetch(`/api/evaluations/${props.recordId}`, {
      headers: {
        'Authorization': `Bearer ${token}`
      }
    })

    if (response.status === 202 || response.status === 404) {
      if (pollingCount.value < maxPolling) {
        pollingCount.value++
        setTimeout(fetchEvaluation, 3000)
        return
      }
      error.value = '评估生成超时，请稍后重试'
      loading.value = false
      return
    }

    if (response.status === 409) {
      const body = await response.json().catch(() => ({}))
      error.value = body.error || '评估生成失败，请稍后重试'
      loading.value = false
      return
    }

    if (!response.ok) {
      const body = await response.json().catch(() => ({}))
      throw new Error(body.error || `获取评估失败: ${response.status}`)
    }

    evaluation.value = await response.json()
    loading.value = false
  } catch (e: any) {
    error.value = e.message
    loading.value = false
  }
}

async function retryEvaluation() {
  const token = auth.getToken()
  if (!token) {
    error.value = '请先登录'
    return
  }

  loading.value = true
  error.value = ''
  pollingCount.value = 0
  try {
    const result = await api.generateEvaluation(props.recordId, token)
    if (result.pending) {
      await fetchEvaluation()
      return
    }
    evaluation.value = result.evaluation as Evaluation
    loading.value = false
  } catch (e: any) {
    error.value = e.message || '重新生成评估失败'
    loading.value = false
  }
}

// 计算得分颜色
function getScoreColor(score: number): string {
  if (score >= 90) return 'var(--color-success)'
  if (score >= 75) return 'var(--color-accent-primary)'
  if (score >= 60) return 'var(--color-warning)'
  return 'var(--color-error)'
}

// 计算环形进度条样式
function getCircleProgress(score: number) {
  const circumference = 2 * Math.PI * 40 // 半径 40
  const offset = circumference - (score / 100) * circumference
  return {
    strokeDasharray: `${circumference}`,
    strokeDashoffset: offset
  }
}

// 格式化时长
function formatDuration(seconds: number): string {
  const safeSeconds = Math.max(0, seconds || 0)
  const mins = Math.floor(safeSeconds / 60)
  const secs = safeSeconds % 60
  return `${mins}分${secs}秒`
}

// 解析列表项
function parseList(text: string): string[] {
  if (!text) return []
  return text.split('\n').filter(item => item.trim())
}

onMounted(() => {
  fetchEvaluation()
})
</script>

<template>
  <div class="evaluation-overlay" @click.self="onClose">
    <div class="evaluation-modal glass">
      <!-- 加载状态 -->
      <div v-if="loading" class="loading-state">
        <div class="loading-spinner"></div>
        <h3>🔄 正在生成评估报告...</h3>
        <p>AI 正在分析您的面试表现，这可能需要几秒钟</p>
        <div class="polling-indicator">
          尝试 {{ pollingCount }}/{{ maxPolling }}
        </div>
      </div>

      <!-- 错误状态 -->
      <div v-else-if="error" class="error-state">
        <span class="error-icon">❌</span>
        <h3>加载失败</h3>
        <p>{{ error }}</p>
        <button @click="retryEvaluation" class="btn btn-primary">重新生成评估</button>
      </div>

      <!-- 评估结果 -->
      <div v-else-if="evaluation" class="evaluation-content">
        <!-- 头部 -->
        <header class="eval-header">
          <h2>📊 面试评估报告</h2>
          <button @click="onClose" class="close-btn">✕</button>
        </header>

        <!-- 面试信息 -->
        <div class="interview-meta">
          <div class="meta-item">
            <span class="meta-label">面试主题</span>
            <span class="meta-value">{{ evaluation.topic }}</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">目标公司</span>
            <span class="meta-value">{{ evaluation.company }}</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">面试时长</span>
            <span class="meta-value">{{ formatDuration(evaluation.durationSeconds) }}</span>
          </div>
        </div>

        <!-- 总分区域 -->
        <div class="score-section">
          <div class="overall-score">
            <svg class="score-ring" viewBox="0 0 100 100">
              <circle class="score-bg" cx="50" cy="50" r="40" />
              <circle 
                class="score-progress" 
                cx="50" cy="50" r="40"
                :style="{
                  ...getCircleProgress(evaluation.overallScore),
                  stroke: getScoreColor(evaluation.overallScore)
                }"
              />
            </svg>
            <div class="score-text">
              <span class="score-number" :style="{ color: getScoreColor(evaluation.overallScore) }">
                {{ evaluation.overallScore }}
              </span>
              <span class="score-label">{{ evaluation.scoreLevel }}</span>
            </div>
          </div>

          <!-- 分项得分 -->
          <div class="sub-scores">
            <div class="sub-score-item">
              <div class="sub-score-header">
                <span>技术能力</span>
                <span :style="{ color: getScoreColor(evaluation.technicalScore) }">
                  {{ evaluation.technicalScore }}
                </span>
              </div>
              <div class="sub-score-bar">
                <div 
                  class="sub-score-fill"
                  :style="{ 
                    width: `${evaluation.technicalScore}%`,
                    background: getScoreColor(evaluation.technicalScore)
                  }"
                ></div>
              </div>
            </div>

            <div class="sub-score-item">
              <div class="sub-score-header">
                <span>沟通表达</span>
                <span :style="{ color: getScoreColor(evaluation.communicationScore) }">
                  {{ evaluation.communicationScore }}
                </span>
              </div>
              <div class="sub-score-bar">
                <div 
                  class="sub-score-fill"
                  :style="{ 
                    width: `${evaluation.communicationScore}%`,
                    background: getScoreColor(evaluation.communicationScore)
                  }"
                ></div>
              </div>
            </div>

            <div class="sub-score-item">
              <div class="sub-score-header">
                <span>问题解决</span>
                <span :style="{ color: getScoreColor(evaluation.problemSolvingScore) }">
                  {{ evaluation.problemSolvingScore }}
                </span>
              </div>
              <div class="sub-score-bar">
                <div 
                  class="sub-score-fill"
                  :style="{ 
                    width: `${evaluation.problemSolvingScore}%`,
                    background: getScoreColor(evaluation.problemSolvingScore)
                  }"
                ></div>
              </div>
            </div>
          </div>
        </div>

        <!-- 详细反馈 -->
        <div class="feedback-section">
          <!-- 优势 -->
          <div class="feedback-card strengths">
            <h4>✅ 优势</h4>
            <ul>
              <li v-for="(item, idx) in parseList(evaluation.strengths)" :key="idx">
                {{ item }}
              </li>
            </ul>
          </div>

          <!-- 待改进 -->
          <div class="feedback-card weaknesses">
            <h4>⚠️ 待改进</h4>
            <ul>
              <li v-for="(item, idx) in parseList(evaluation.weaknesses)" :key="idx">
                {{ item }}
              </li>
            </ul>
          </div>
        </div>

        <!-- 改进建议 -->
        <div class="suggestions-section">
          <h4>💡 改进建议</h4>
          <p>{{ evaluation.suggestions }}</p>
        </div>

        <!-- 综合评语 -->
        <div class="summary-section">
          <h4>📝 综合评语</h4>
          <p>{{ evaluation.detailedFeedback }}</p>
        </div>

        <!-- 底部操作 -->
        <div class="eval-footer">
          <button @click="onClose" class="btn btn-primary">关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.evaluation-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.8);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: var(--spacing-lg);
  animation: fadeIn 0.3s ease;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

.evaluation-modal {
  max-width: 600px;
  width: 100%;
  max-height: 90vh;
  overflow-y: auto;
  border-radius: var(--radius-xl);
  padding: var(--spacing-xl);
  animation: slideUp 0.3s ease;
}

@keyframes slideUp {
  from {
    opacity: 0;
    transform: translateY(20px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* 加载状态 */
.loading-state {
  text-align: center;
  padding: var(--spacing-2xl);
}

.loading-spinner {
  width: 60px;
  height: 60px;
  border: 4px solid rgba(255, 255, 255, 0.1);
  border-top-color: var(--color-accent-primary);
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin: 0 auto var(--spacing-lg);
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.loading-state h3 {
  margin-bottom: var(--spacing-sm);
}

.loading-state p {
  color: var(--color-text-secondary);
}

.polling-indicator {
  margin-top: var(--spacing-md);
  font-size: 0.875rem;
  color: var(--color-text-muted);
}

/* 错误状态 */
.error-state {
  text-align: center;
  padding: var(--spacing-2xl);
}

.error-icon {
  font-size: 3rem;
  display: block;
  margin-bottom: var(--spacing-md);
}

/* 评估内容 */
.evaluation-content {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-lg);
}

.eval-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.eval-header h2 {
  font-size: 1.5rem;
  background: var(--color-accent-gradient);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

.close-btn {
  background: none;
  border: none;
  font-size: 1.5rem;
  color: var(--color-text-muted);
  cursor: pointer;
  padding: var(--spacing-sm);
  line-height: 1;
  transition: color 0.2s;
}

.close-btn:hover {
  color: var(--color-text-primary);
}

/* 面试信息 */
.interview-meta {
  display: flex;
  justify-content: space-around;
  padding: var(--spacing-md);
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-lg);
}

.meta-item {
  text-align: center;
}

.meta-label {
  display: block;
  font-size: 0.75rem;
  color: var(--color-text-muted);
  text-transform: uppercase;
  letter-spacing: 0.05em;
  margin-bottom: var(--spacing-xs);
}

.meta-value {
  font-weight: 600;
  color: var(--color-text-primary);
}

/* 分数区域 */
.score-section {
  display: flex;
  gap: var(--spacing-xl);
  align-items: center;
}

.overall-score {
  position: relative;
  width: 120px;
  height: 120px;
  flex-shrink: 0;
}

.score-ring {
  width: 100%;
  height: 100%;
  transform: rotate(-90deg);
}

.score-bg {
  fill: none;
  stroke: rgba(255, 255, 255, 0.1);
  stroke-width: 8;
}

.score-progress {
  fill: none;
  stroke-width: 8;
  stroke-linecap: round;
  transition: stroke-dashoffset 1s ease;
}

.score-text {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  text-align: center;
}

.score-number {
  display: block;
  font-size: 2rem;
  font-weight: 700;
}

.score-label {
  font-size: 0.75rem;
  color: var(--color-text-muted);
}

.sub-scores {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: var(--spacing-md);
}

.sub-score-item {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-xs);
}

.sub-score-header {
  display: flex;
  justify-content: space-between;
  font-size: 0.875rem;
}

.sub-score-bar {
  height: 6px;
  background: rgba(255, 255, 255, 0.1);
  border-radius: var(--radius-full);
  overflow: hidden;
}

.sub-score-fill {
  height: 100%;
  border-radius: var(--radius-full);
  transition: width 1s ease;
}

/* 反馈区 */
.feedback-section {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--spacing-md);
}

.feedback-card {
  padding: var(--spacing-md);
  border-radius: var(--radius-lg);
  background: rgba(255, 255, 255, 0.03);
}

.feedback-card h4 {
  margin-bottom: var(--spacing-sm);
  font-size: 0.875rem;
}

.feedback-card ul {
  list-style: none;
  padding: 0;
  margin: 0;
}

.feedback-card li {
  padding: var(--spacing-xs) 0;
  font-size: 0.875rem;
  color: var(--color-text-secondary);
  padding-left: var(--spacing-md);
  position: relative;
}

.feedback-card li::before {
  content: '•';
  position: absolute;
  left: 0;
  color: var(--color-text-muted);
}

.strengths {
  border-left: 3px solid var(--color-success);
}

.weaknesses {
  border-left: 3px solid var(--color-warning);
}

/* 建议和评语 */
.suggestions-section,
.summary-section {
  padding: var(--spacing-md);
  border-radius: var(--radius-lg);
  background: rgba(255, 255, 255, 0.03);
}

.suggestions-section h4,
.summary-section h4 {
  margin-bottom: var(--spacing-sm);
  font-size: 0.875rem;
}

.suggestions-section p,
.summary-section p {
  font-size: 0.875rem;
  color: var(--color-text-secondary);
  line-height: 1.6;
}

/* 底部 */
.eval-footer {
  display: flex;
  justify-content: center;
  padding-top: var(--spacing-md);
}

.eval-footer .btn {
  min-width: 120px;
}

/* 响应式 */
@media (max-width: 600px) {
  .score-section {
    flex-direction: column;
  }

  .feedback-section {
    grid-template-columns: 1fr;
  }

  .interview-meta {
    flex-direction: column;
    gap: var(--spacing-md);
  }
}
</style>
