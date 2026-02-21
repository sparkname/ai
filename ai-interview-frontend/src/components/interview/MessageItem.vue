<script setup lang="ts">
import type { Message } from '../../types/interview';

defineProps<{
  message: Message;
}>();
</script>

<template>
  <div 
    class="message fade-in"
    :class="message.role"
  >
    <div class="message-avatar">
      {{ message.role === 'user' ? '👤' : message.role === 'ai' ? '🤖' : 'ℹ️' }}
    </div>
    <div class="message-content">
      <div class="message-text">{{ message.text }}</div>
      <div class="message-time">{{ message.time }}</div>
    </div>
  </div>
</template>

<style scoped>
.message {
  display: flex;
  gap: 1rem;
  max-width: 85%;
  animation: fadeIn 0.3s ease;
}

.message.user {
  flex-direction: row-reverse;
  align-self: flex-end;
}

.message.system {
  align-self: center;
  max-width: 100%;
}

.message-avatar {
  width: 40px;
  height: 40px;
  border-radius: 9999px;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 1.25rem;
  flex-shrink: 0;
}

.message-content {
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  padding: 1rem;
  border-radius: 1rem;
  border: 1px solid rgba(255, 255, 255, 0.05);
}

.message.user .message-content {
  background: var(--color-accent-gradient, linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%));
  border: none;
}

.message.system .message-content {
  background: transparent;
  border: none;
  text-align: center;
}

.message.system .message-avatar {
  display: none;
}

.message-text {
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

.message.system .message-text {
  color: var(--color-text-muted, #6b7280);
  font-size: 0.875rem;
}

.message-time {
  font-size: 0.75rem;
  color: var(--color-text-muted, #6b7280);
  margin-top: 0.25rem;
}

.message.user .message-time {
  color: rgba(255, 255, 255, 0.6);
}

@keyframes fadeIn {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
