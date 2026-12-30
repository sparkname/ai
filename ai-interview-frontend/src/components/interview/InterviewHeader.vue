<script setup lang="ts">
import StatusIndicator from './StatusIndicator.vue';
import type { InterviewStatus } from '../../types/interview';

defineProps<{
  status: InterviewStatus;
  username?: string;
}>();

const emit = defineEmits<{
  (e: 'logout'): void;
  (e: 'history'): void;
}>();

function handleLogout() {
  emit('logout');
}

function handleHistory() {
  emit('history');
}
</script>

<template>
  <header class="header glass">
    <div class="header-content">
      <div class="logo">
        <span class="logo-icon">🎯</span>
        <h1>AI 模拟面试官</h1>
      </div>
      <div class="header-right">
        <div class="user-info" v-if="username">
          <span class="user-avatar">👤</span>
          <span class="user-name">{{ username }}</span>
        </div>
        <StatusIndicator :status="status" />
        <button @click="handleHistory" class="btn-icon" title="面试历史">
          📚
        </button>
        <button @click="handleLogout" class="btn-icon" title="退出登录">
          🚪
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: 100;
  padding: 1rem 2rem;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  backdrop-filter: blur(10px);
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.logo {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.logo-icon {
  font-size: 1.5rem;
}

.logo h1 {
  font-size: 1.25rem;
  font-weight: 700;
  background: var(--color-accent-gradient, linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%));
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 1rem;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.5rem 1rem;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  border-radius: 9999px;
  font-size: 0.875rem;
}

.user-avatar {
  font-size: 1rem;
}

.user-name {
  color: var(--color-text-secondary, #9ca3af);
}

.btn-icon {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  border: 1px solid rgba(255, 255, 255, 0.1);
  cursor: pointer;
  font-size: 1.25rem;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s ease;
}

.btn-icon:hover {
  background: rgba(255, 255, 255, 0.1);
  transform: scale(1.05);
}

@media (max-width: 768px) {
  .header {
    padding: 0.75rem 1rem;
  }
  
  .logo h1 {
    font-size: 1rem;
  }
  
  .user-info {
    display: none;
  }
}
</style>
