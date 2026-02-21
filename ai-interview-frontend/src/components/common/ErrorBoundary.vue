<script setup lang="ts">
import { ref, onErrorCaptured } from 'vue';

const props = defineProps<{
  fallbackMessage?: string;
}>();

const emit = defineEmits<{
  (e: 'error', error: Error): void;
  (e: 'retry'): void;
}>();

const error = ref<Error | null>(null);
const errorMessage = ref<string>('');

// 捕获子组件错误
onErrorCaptured((err: Error) => {
  error.value = err;
  errorMessage.value = err.message || props.fallbackMessage || '出现了一些问题';
  emit('error', err);
  return false; // 阻止错误继续传播
});

function retry() {
  error.value = null;
  errorMessage.value = '';
  emit('retry');
}

function clearError() {
  error.value = null;
  errorMessage.value = '';
}

// 暴露方法供父组件调用
defineExpose({
  clearError,
  setError: (err: Error) => {
    error.value = err;
    errorMessage.value = err.message;
  }
});
</script>

<template>
  <div v-if="error" class="error-boundary">
    <div class="error-container glass">
      <div class="error-icon">⚠️</div>
      <h3 class="error-title">出错了</h3>
      <p class="error-message">{{ errorMessage }}</p>
      <div class="error-actions">
        <button @click="retry" class="btn btn-primary">
          🔄 重试
        </button>
        <button @click="clearError" class="btn btn-secondary">
          ✕ 关闭
        </button>
      </div>
    </div>
  </div>
  <slot v-else></slot>
</template>

<style scoped>
.error-boundary {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 200px;
  padding: 2rem;
}

.error-container {
  padding: 2rem;
  border-radius: var(--radius-xl, 1rem);
  text-align: center;
  max-width: 400px;
  width: 100%;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  border: 1px solid rgba(239, 68, 68, 0.3);
}

.error-icon {
  font-size: 3rem;
  margin-bottom: 1rem;
}

.error-title {
  font-size: 1.25rem;
  font-weight: 600;
  margin-bottom: 0.5rem;
  color: var(--color-error, #ef4444);
}

.error-message {
  color: var(--color-text-secondary, #9ca3af);
  margin-bottom: 1.5rem;
  line-height: 1.5;
}

.error-actions {
  display: flex;
  gap: 1rem;
  justify-content: center;
}

.btn {
  padding: 0.75rem 1.5rem;
  border-radius: var(--radius-md, 0.5rem);
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;
  border: none;
}

.btn-primary {
  background: var(--color-accent-gradient, linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%));
  color: white;
}

.btn-primary:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(99, 102, 241, 0.4);
}

.btn-secondary {
  background: var(--color-bg-secondary, rgba(255, 255, 255, 0.1));
  color: var(--color-text-primary, #fff);
}

.btn-secondary:hover {
  background: rgba(255, 255, 255, 0.15);
}
</style>
