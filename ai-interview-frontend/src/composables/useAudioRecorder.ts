// composables/useAudioRecorder.ts - 音频录制管理
import { ref, onUnmounted, type Ref } from 'vue';

export interface UseAudioRecorderOptions {
  volumeThreshold?: number;
  silenceDuration?: number;
  onAudioReady?: (blob: Blob) => void;
  onSilenceDetected?: () => void;
}

export function useAudioRecorder(options: UseAudioRecorderOptions = {}) {
  const {
    volumeThreshold = 30,
    silenceDuration = 1500,
    onAudioReady,
    onSilenceDetected
  } = options;

  const isRecording = ref(false);
  const analyser: Ref<AnalyserNode | null> = ref(null);
  
  let mediaRecorder: MediaRecorder | null = null;
  let audioChunks: Blob[] = [];
  let audioContext: AudioContext | null = null;
  let silenceStart: number | null = null;
  let vadRequestId: number | null = null;
  let stream: MediaStream | null = null;

  // 播放提示音
  function playTone(type: 'start' | 'stop') {
    if (!audioContext) {
      audioContext = new (window.AudioContext || (window as any).webkitAudioContext)();
    }
    
    if (audioContext.state === 'suspended') {
      audioContext.resume();
    }

    const oscillator = audioContext.createOscillator();
    const gainNode = audioContext.createGain();

    oscillator.connect(gainNode);
    gainNode.connect(audioContext.destination);

    if (type === 'start') {
      oscillator.type = 'sine';
      oscillator.frequency.setValueAtTime(880, audioContext.currentTime);
      oscillator.frequency.exponentialRampToValueAtTime(1760, audioContext.currentTime + 0.1);
      gainNode.gain.setValueAtTime(0.1, audioContext.currentTime);
      gainNode.gain.exponentialRampToValueAtTime(0.01, audioContext.currentTime + 0.1);
      oscillator.start();
      oscillator.stop(audioContext.currentTime + 0.1);
    } else {
      oscillator.type = 'sine';
      oscillator.frequency.setValueAtTime(440, audioContext.currentTime);
      oscillator.frequency.exponentialRampToValueAtTime(220, audioContext.currentTime + 0.15);
      gainNode.gain.setValueAtTime(0.1, audioContext.currentTime);
      gainNode.gain.exponentialRampToValueAtTime(0.01, audioContext.currentTime + 0.15);
      oscillator.start();
      oscillator.stop(audioContext.currentTime + 0.15);
    }
  }

  // 开始 VAD 检测
  function startVAD() {
    if (!analyser.value) return;
    
    const bufferLength = analyser.value.frequencyBinCount;
    const dataArray = new Uint8Array(bufferLength);
    silenceStart = null;
    
    function checkSilence() {
      if (!isRecording.value || !analyser.value) return;
      
      analyser.value.getByteFrequencyData(dataArray);
      
      let sum = 0;
      for (let i = 0; i < bufferLength; i++) {
        sum += dataArray[i] || 0;
      }
      const average = sum / bufferLength;
      
      if (average < volumeThreshold) {
        if (silenceStart === null) {
          silenceStart = Date.now();
        } else if (Date.now() - silenceStart > silenceDuration) {
          console.log('🔇 检测到静默，自动停止');
          onSilenceDetected?.();
          stopRecording();
          return;
        }
      } else {
        silenceStart = null;
      }
      
      vadRequestId = requestAnimationFrame(checkSilence);
    }
    
    checkSilence();
  }

  // 停止 VAD 检测
  function stopVAD() {
    if (vadRequestId) {
      cancelAnimationFrame(vadRequestId);
      vadRequestId = null;
    }
    silenceStart = null;
  }

  // 开始录音
  async function startRecording(enableVAD: boolean = true): Promise<boolean> {
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      
      // 初始化音频分析器
      if (!audioContext) {
        audioContext = new (window.AudioContext || (window as any).webkitAudioContext)();
      }
      if (audioContext.state === 'suspended') {
        await audioContext.resume();
      }
      
      const source = audioContext.createMediaStreamSource(stream);
      analyser.value = audioContext.createAnalyser();
      analyser.value.fftSize = 512;
      source.connect(analyser.value);

      const mimeType = MediaRecorder.isTypeSupported('audio/webm')
        ? 'audio/webm'
        : MediaRecorder.isTypeSupported('audio/mp4')
          ? 'audio/mp4'
          : '';
      mediaRecorder = mimeType
        ? new MediaRecorder(stream, { mimeType })
        : new MediaRecorder(stream);
      audioChunks = [];
      
      mediaRecorder.ondataavailable = (event) => {
        if (event.data.size > 0) {
          audioChunks.push(event.data);
        }
      };
      
      mediaRecorder.onstop = () => {
        const audioBlob = new Blob(audioChunks, { type: 'audio/webm' });
        onAudioReady?.(audioBlob);
        
        // 停止所有音轨
        stream?.getTracks().forEach(track => track.stop());
        stream = null;
      };
      
      mediaRecorder.start();
      isRecording.value = true;
      playTone('start');
      
      // 开启 VAD 检测
      if (enableVAD) {
        startVAD();
      }
      
      return true;
    } catch (error) {
      console.error('麦克风权限错误:', error);
      return false;
    }
  }

  // 停止录音
  function stopRecording() {
    stopVAD();
    
    if (mediaRecorder && mediaRecorder.state === 'recording') {
      mediaRecorder.stop();
      isRecording.value = false;
      playTone('stop');
    }
  }

  // 清理资源
  function cleanup() {
    stopRecording();
    stopVAD();
    
    if (stream) {
      stream.getTracks().forEach(track => track.stop());
      stream = null;
    }
    
    if (audioContext) {
      audioContext.close();
      audioContext = null;
    }
    
    analyser.value = null;
  }

  // 组件卸载时清理
  onUnmounted(() => {
    cleanup();
  });

  return {
    isRecording,
    analyser,
    startRecording,
    stopRecording,
    startVAD,
    stopVAD,
    cleanup
  };
}
