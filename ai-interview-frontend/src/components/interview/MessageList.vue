<script setup lang="ts">
import { ref, watch, nextTick } from 'vue';
import type { Message } from '../../types/interview';
import MessageItem from './MessageItem.vue';

const props = defineProps<{
  messages: Message[];
}>();

const containerRef = ref<HTMLElement | null>(null);

// 监听消息变化，自动滚动到底部
watch(
  () => props.messages.length,
  () => {
    nextTick(() => {
      scrollToBottom();
    });
  }
);

// 监听最后一条消息的文本变化（打字机效果）
watch(
  () => props.messages[props.messages.length - 1]?.text,
  () => {
    nextTick(() => {
      scrollToBottom();
    });
  }
);

function scrollToBottom() {
  if (containerRef.value) {
    containerRef.value.scrollTop = containerRef.value.scrollHeight;
  }
}

// 暴露滚动方法
defineExpose({
  scrollToBottom
});
</script>

<template>
  <div ref="containerRef" class="messages-container">
    <TransitionGroup name="message">
      <MessageItem
        v-for="msg in messages"
        :key="msg.id"
        :message="msg"
      />
    </TransitionGroup>
    
    <div v-if="messages.length === 0" class="empty-state">
      <span class="empty-icon">💬</span>
      <p>面试对话将在这里显示</p>
    </div>
  </div>
</template>

<style scoped>
.messages-container {
  flex: 1;
  overflow-y: auto;
  padding: 1rem 0;
  display: flex;
  flex-direction: column;
  gap: 1rem;
  scroll-behavior: smooth;
}

.messages-container::-webkit-scrollbar {
  width: 6px;
}

.messages-container::-webkit-scrollbar-track {
  background: transparent;
}

.messages-container::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 3px;
}

.messages-container::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.2);
}

.empty-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--color-text-muted, #6b7280);
  gap: 0.5rem;
}

.empty-icon {
  font-size: 3rem;
  opacity: 0.5;
}

/* 消息过渡动画 */
.message-enter-active {
  transition: all 0.3s ease;
}

.message-leave-active {
  transition: all 0.2s ease;
}

.message-enter-from {
  opacity: 0;
  transform: translateY(20px);
}

.message-leave-to {
  opacity: 0;
  transform: translateX(-20px);
}
</style>
