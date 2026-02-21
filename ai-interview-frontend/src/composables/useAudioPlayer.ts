// composables/useAudioPlayer.ts - 音频播放管理
import { ref, onUnmounted } from 'vue';

export function useAudioPlayer() {
  const currentAudio = ref<HTMLAudioElement | null>(null);
  const isPlaying = ref(false);

  // 播放音频
  async function playAudio(audioBlob: Blob): Promise<void> {
    // 先停止当前播放
    stopAudio();
    
    const audioUrl = URL.createObjectURL(audioBlob);
    const audio = new Audio(audioUrl);
    currentAudio.value = audio;
    
    return new Promise((resolve, reject) => {
      audio.onended = () => {
        URL.revokeObjectURL(audioUrl);
        currentAudio.value = null;
        isPlaying.value = false;
        resolve();
      };
      
      audio.onerror = (e) => {
        URL.revokeObjectURL(audioUrl);
        currentAudio.value = null;
        isPlaying.value = false;
        reject(e);
      };
      
      audio.play()
        .then(() => {
          isPlaying.value = true;
        })
        .catch(reject);
    });
  }

  // 停止播放
  function stopAudio() {
    if (currentAudio.value) {
      currentAudio.value.pause();
      currentAudio.value.currentTime = 0;
      currentAudio.value = null;
      isPlaying.value = false;
    }
  }

  // 暂停播放
  function pauseAudio() {
    if (currentAudio.value && isPlaying.value) {
      currentAudio.value.pause();
      isPlaying.value = false;
    }
  }

  // 恢复播放
  function resumeAudio() {
    if (currentAudio.value && !isPlaying.value) {
      currentAudio.value.play();
      isPlaying.value = true;
    }
  }

  // 组件卸载时清理
  onUnmounted(() => {
    stopAudio();
  });

  return {
    currentAudio,
    isPlaying,
    playAudio,
    stopAudio,
    pauseAudio,
    resumeAudio
  };
}
