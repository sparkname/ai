<script setup lang="ts">
import { computed } from 'vue';
import type { InterviewStatus } from '../../types/interview';

const props = defineProps<{
  status: InterviewStatus;
}>();

const statusConfig = computed(() => {
  const configs: Record<InterviewStatus, { text: string; color: string; animate: boolean }> = {
    idle: { text: '未连接', color: 'gray', animate: false },
    connecting: { text: '连接中...', color: 'yellow', animate: true },
    connected: { text: '等待中', color: 'green', animate: false },
    recording: { text: '🎤 录音中...', color: 'red', animate: true },
    recognizing: { text: '🔍 识别中...', color: 'yellow', animate: true },
    thinking: { text: '🧠 思考中...', color: 'yellow', animate: true },
    speaking: { text: '🔊 回答中...', color: 'blue', animate: true }
  };
  return configs[props.status] || configs.idle;
});
</script>

<template>
  <div class="status-indicator" :class="[status, { animate: statusConfig.animate }]">
    <span class="status-dot" :class="statusConfig.color"></span>
    <span class="status-text">{{ statusConfig.text }}</span>
  </div>
</template>

<style scoped>
.status-indicator {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.5rem 1rem;
  border-radius: 9999px;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  font-size: 0.875rem;
  color: var(--color-text-secondary, #9ca3af);
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  transition: background-color 0.3s ease;
}

.status-dot.gray {
  background: #6b7280;
}

.status-dot.green {
  background: #10b981;
}

.status-dot.red {
  background: #ef4444;
}

.status-dot.yellow {
  background: #f59e0b;
}

.status-dot.blue {
  background: #6366f1;
}

.status-indicator.animate .status-dot {
  animation: pulse 1s infinite;
}

.status-indicator.recording .status-dot {
  animation: pulse 1s infinite;
}

.status-indicator.recognizing .status-dot,
.status-indicator.thinking .status-dot {
  animation: pulse 0.5s infinite;
}

.status-indicator.speaking .status-dot {
  animation: pulse 0.8s infinite;
}

@keyframes pulse {
  0%, 100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.5;
    transform: scale(1.2);
  }
}
</style>
