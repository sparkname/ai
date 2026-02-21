// composables/useKeyboard.ts - 键盘快捷键管理
import { onMounted, onUnmounted } from 'vue';

export interface KeyboardHandlers {
  toggleRecord?: () => void;
  stopPlaying?: () => void;
  endInterview?: () => void;
}

export function useKeyboardShortcuts(handlers: KeyboardHandlers) {
  function handleKeydown(event: KeyboardEvent) {
    // 如果焦点在输入框内，不触发快捷键
    if (
      event.target instanceof HTMLInputElement ||
      event.target instanceof HTMLTextAreaElement ||
      event.target instanceof HTMLSelectElement
    ) {
      return;
    }

    // 空格键：开始/停止录音
    if (event.code === 'Space' && !event.repeat) {
      event.preventDefault();
      handlers.toggleRecord?.();
    }
    
    // Escape：停止 AI 播放
    if (event.code === 'Escape') {
      event.preventDefault();
      handlers.stopPlaying?.();
    }
    
    // Ctrl+Enter：结束面试
    if (event.ctrlKey && event.code === 'Enter') {
      event.preventDefault();
      handlers.endInterview?.();
    }
  }

  onMounted(() => {
    window.addEventListener('keydown', handleKeydown);
  });

  onUnmounted(() => {
    window.removeEventListener('keydown', handleKeydown);
  });
}
