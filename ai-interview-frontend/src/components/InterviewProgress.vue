<template>
  <div class="interview-progress">
    <div class="progress-header">
      <span class="progress-label">面试进度</span>
      <span class="progress-percent">{{ Math.round(progress) }}%</span>
    </div>
    <div class="progress-track">
      <div 
        class="progress-bar" 
        :style="{ width: `${progress}%` }"
        :class="{ 'complete': progress >= 100 }"
      ></div>
    </div>
    <div class="progress-info">
      <span class="info-item">
        <span class="info-icon">💬</span>
        已回答 {{ answeredCount }} 个问题
      </span>
      <span class="info-item">
        <span class="info-icon">⏱️</span>
        预计还需 {{ estimatedTime }} 分钟
      </span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue';

const props = withDefaults(defineProps<{
  answeredCount: number;
  totalQuestions?: number;
  startTime?: number;
}>(), {
  totalQuestions: 10,
  startTime: Date.now()
});

// 计算进度百分比
const progress = computed(() => {
  return Math.min((props.answeredCount / props.totalQuestions) * 100, 100);
});

// 估算剩余时间（假设每个问题平均 3 分钟）
const estimatedTime = computed(() => {
  const remaining = props.totalQuestions - props.answeredCount;
  const avgTimePerQuestion = 3; // 分钟
  return Math.max(remaining * avgTimePerQuestion, 0);
});
</script>

<style scoped>
.interview-progress {
  padding: var(--spacing-md);
  background: var(--color-bg-glass);
  border-radius: var(--radius-md);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.progress-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--spacing-sm);
}

.progress-label {
  font-size: 0.875rem;
  color: var(--color-text-secondary);
}

.progress-percent {
  font-size: 0.875rem;
  font-weight: 600;
  color: var(--color-accent-primary);
}

.progress-track {
  height: 8px;
  background: rgba(255, 255, 255, 0.1);
  border-radius: var(--radius-full);
  overflow: hidden;
  margin-bottom: var(--spacing-md);
}

.progress-bar {
  height: 100%;
  background: var(--color-accent-gradient);
  border-radius: var(--radius-full);
  transition: width 0.5s ease;
  position: relative;
}

.progress-bar::after {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: linear-gradient(
    90deg,
    transparent 0%,
    rgba(255, 255, 255, 0.3) 50%,
    transparent 100%
  );
  animation: shimmer 2s infinite;
}

.progress-bar.complete {
  background: var(--color-success);
}

.progress-bar.complete::after {
  animation: none;
}

@keyframes shimmer {
  0% {
    transform: translateX(-100%);
  }
  100% {
    transform: translateX(100%);
  }
}

.progress-info {
  display: flex;
  justify-content: space-between;
  gap: var(--spacing-md);
}

.info-item {
  display: flex;
  align-items: center;
  gap: var(--spacing-xs);
  font-size: 0.813rem;
  color: var(--color-text-muted);
}

.info-icon {
  font-size: 1rem;
}

/* 移动端适配 */
@media (max-width: 480px) {
  .progress-info {
    flex-direction: column;
    gap: var(--spacing-xs);
  }
}
</style>
