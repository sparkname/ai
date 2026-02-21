<script setup lang="ts">
import { computed } from 'vue';
import type { InterviewStatus } from '../../types/interview';

const props = defineProps<{
  status: InterviewStatus;
  isRecording: boolean;
  isHandsFree: boolean;
}>();

const emit = defineEmits<{
  (e: 'recordStart'): void;
  (e: 'recordStop'): void;
  (e: 'interrupt'): void;
}>();

function handleRecordStart() {
  emit('recordStart');
}

function handleRecordStop() {
  emit('recordStop');
}

function handleInterrupt() {
  emit('interrupt');
}

const isDisabled = computed(() => props.status === 'recognizing' || props.status === 'thinking');
</script>

<template>
  <button 
    v-if="status === 'speaking'"
    @click="handleInterrupt"
    class="btn btn-danger btn-record"
  >
    <span class="record-icon">⏹️</span>
    <span>打断</span>
  </button>
  
  <button 
    v-else
    @mousedown="handleRecordStart"
    @mouseup="handleRecordStop"
    @mouseleave="handleRecordStop"
    @touchstart.prevent="handleRecordStart"
    @touchend.prevent="handleRecordStop"
    class="btn btn-record"
    :class="{ recording: isRecording }"
    :disabled="isDisabled"
  >
    <span class="record-icon">🎤</span>
    <span class="record-text">
      {{ isRecording 
        ? (isHandsFree ? '聆听中(点击停止)...' : '松开发送') 
        : (isHandsFree ? '点击说话' : '按住说话') 
      }}
    </span>
  </button>
</template>

<style scoped>
.btn-record {
  flex: 1;
  max-width: 300px;
  padding: 1rem 1.5rem;
  background: var(--color-accent-gradient, linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%));
  color: white;
  border: none;
  border-radius: 9999px;
  font-size: 1rem;
  font-weight: 600;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  transition: all 0.3s ease;
}

.btn-record:hover:not(:disabled) {
  transform: scale(1.02);
  box-shadow: 0 0 30px rgba(99, 102, 241, 0.4);
}

.btn-record:active:not(:disabled),
.btn-record.recording {
  transform: scale(0.98);
}

.btn-record.recording {
  background: linear-gradient(135deg, #ef4444 0%, #dc2626 100%);
  animation: pulse 1s infinite;
}

.btn-record:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.btn-danger {
  background: linear-gradient(135deg, #ef4444 0%, #dc2626 100%);
}

.record-icon {
  font-size: 1.5rem;
}

@keyframes pulse {
  0%, 100% {
    box-shadow: 0 0 0 0 rgba(239, 68, 68, 0.4);
  }
  50% {
    box-shadow: 0 0 0 10px rgba(239, 68, 68, 0);
  }
}

@media (max-width: 768px) {
  .btn-record {
    max-width: 100%;
    padding: 1.25rem 1rem;
  }
  
  .record-text {
    font-size: 0.875rem;
  }
}
</style>
