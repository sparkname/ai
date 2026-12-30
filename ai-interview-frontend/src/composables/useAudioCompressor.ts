// composables/useAudioCompressor.ts - 音频压缩工具
import { ref } from 'vue';

export interface AudioCompressionOptions {
  /** 目标采样率 (默认 16000 Hz，适合语音识别) */
  targetSampleRate?: number;
  /** 目标声道数 (默认 1，单声道) */
  targetChannels?: number;
  /** 音频质量 0-1 (默认 0.6) */
  quality?: number;
}

/**
 * 音频压缩 Composable
 * 用于在发送到服务器前压缩音频数据，减少传输量
 */
export function useAudioCompressor(options: AudioCompressionOptions = {}) {
  const {
    targetSampleRate = 16000,
    targetChannels = 1,
    quality = 0.6
  } = options;

  const isCompressing = ref(false);
  const compressionRatio = ref(0);

  /**
   * 压缩音频 Blob
   * @param blob 原始音频 Blob
   * @returns 压缩后的音频 Blob
   */
  async function compressAudio(blob: Blob): Promise<Blob> {
    isCompressing.value = true;
    const originalSize = blob.size;

    try {
      // 创建 AudioContext 用于重新采样
      const audioContext = new AudioContext({ sampleRate: targetSampleRate });
      
      // 解码原始音频
      const arrayBuffer = await blob.arrayBuffer();
      const audioBuffer = await audioContext.decodeAudioData(arrayBuffer);
      
      // 重新采样并转换声道
      const resampledBuffer = resampleAudioBuffer(audioBuffer, audioContext, targetChannels);
      
      // 转换为 WAV 格式 (更小且兼容性好)
      const wavBlob = audioBufferToWav(resampledBuffer, quality);
      
      // 计算压缩比
      compressionRatio.value = Math.round((1 - wavBlob.size / originalSize) * 100);
      
      console.log(`🎵 音频压缩完成: ${formatBytes(originalSize)} → ${formatBytes(wavBlob.size)} (节省 ${compressionRatio.value}%)`);
      
      await audioContext.close();
      return wavBlob;
    } catch (error) {
      console.error('音频压缩失败:', error);
      // 压缩失败时返回原始数据
      return blob;
    } finally {
      isCompressing.value = false;
    }
  }

  /**
   * 重新采样音频缓冲区
   */
  function resampleAudioBuffer(
    audioBuffer: AudioBuffer, 
    audioContext: AudioContext,
    channels: number
  ): AudioBuffer {
    const targetLength = Math.round(audioBuffer.length * targetSampleRate / audioBuffer.sampleRate);
    const offlineContext = new OfflineAudioContext(
      channels,
      targetLength,
      targetSampleRate
    );

    const source = offlineContext.createBufferSource();
    source.buffer = audioBuffer;
    source.connect(offlineContext.destination);
    source.start(0);

    // 注意：这是同步返回，实际处理在 renderToBuffer 中
    // 由于 OfflineAudioContext.startRendering() 是异步的，
    // 这里我们使用简化的实现
    
    // 创建新的缓冲区
    const newBuffer = audioContext.createBuffer(
      channels,
      targetLength,
      targetSampleRate
    );

    // 对每个声道进行重采样
    for (let channel = 0; channel < channels; channel++) {
      const inputData = channel < audioBuffer.numberOfChannels 
        ? audioBuffer.getChannelData(channel)
        : audioBuffer.getChannelData(0); // 如果源声道不够，使用第一个声道
      const outputData = newBuffer.getChannelData(channel);
      
      // 线性插值重采样
      const ratio = audioBuffer.length / targetLength;
      for (let i = 0; i < targetLength; i++) {
        const srcIndex = i * ratio;
        const srcIndexFloor = Math.floor(srcIndex);
        const srcIndexCeil = Math.min(srcIndexFloor + 1, audioBuffer.length - 1);
        const fraction = srcIndex - srcIndexFloor;
        
        const start = inputData[srcIndexFloor] ?? 0;
        const end = inputData[srcIndexCeil] ?? start;
        outputData[i] = start * (1 - fraction) + end * fraction;
      }
    }

    return newBuffer;
  }

  /**
   * 将 AudioBuffer 转换为 WAV Blob
   */
  function audioBufferToWav(audioBuffer: AudioBuffer, _quality: number): Blob {
    const numChannels = audioBuffer.numberOfChannels;
    const sampleRate = audioBuffer.sampleRate;
    const format = 1; // PCM
    const bitDepth = 16;
    
    const bytesPerSample = bitDepth / 8;
    const blockAlign = numChannels * bytesPerSample;
    
    const samples = interleaveChannels(audioBuffer);
    const dataLength = samples.length * bytesPerSample;
    const buffer = new ArrayBuffer(44 + dataLength);
    const view = new DataView(buffer);
    
    // WAV 文件头
    writeString(view, 0, 'RIFF');
    view.setUint32(4, 36 + dataLength, true);
    writeString(view, 8, 'WAVE');
    writeString(view, 12, 'fmt ');
    view.setUint32(16, 16, true); // fmt chunk size
    view.setUint16(20, format, true);
    view.setUint16(22, numChannels, true);
    view.setUint32(24, sampleRate, true);
    view.setUint32(28, sampleRate * blockAlign, true);
    view.setUint16(32, blockAlign, true);
    view.setUint16(34, bitDepth, true);
    writeString(view, 36, 'data');
    view.setUint32(40, dataLength, true);
    
    // 写入音频数据
    floatTo16BitPCM(view, 44, samples);
    
    return new Blob([buffer], { type: 'audio/wav' });
  }

  /**
   * 交错多声道数据
   */
  function interleaveChannels(audioBuffer: AudioBuffer): Float32Array {
    const numChannels = audioBuffer.numberOfChannels;
    const length = audioBuffer.length;
    const result = new Float32Array(length * numChannels);
    
    for (let i = 0; i < length; i++) {
      for (let channel = 0; channel < numChannels; channel++) {
        result[i * numChannels + channel] = audioBuffer.getChannelData(channel)[i] ?? 0;
      }
    }
    
    return result;
  }

  /**
   * 写入字符串到 DataView
   */
  function writeString(view: DataView, offset: number, str: string) {
    for (let i = 0; i < str.length; i++) {
      view.setUint8(offset + i, str.charCodeAt(i));
    }
  }

  /**
   * 将浮点数转换为 16 位 PCM
   */
  function floatTo16BitPCM(view: DataView, offset: number, samples: Float32Array) {
    for (let i = 0; i < samples.length; i++, offset += 2) {
      const s = Math.max(-1, Math.min(1, samples[i] ?? 0));
      view.setInt16(offset, s < 0 ? s * 0x8000 : s * 0x7FFF, true);
    }
  }

  /**
   * 格式化字节大小
   */
  function formatBytes(bytes: number): string {
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / (1024 * 1024)).toFixed(2) + ' MB';
  }

  /**
   * 快速压缩 - 仅转换格式，不重采样
   */
  async function quickCompress(blob: Blob): Promise<Blob> {
    // 对于小文件直接返回
    if (blob.size < 50 * 1024) { // 小于 50KB
      return blob;
    }
    return compressAudio(blob);
  }

  return {
    isCompressing,
    compressionRatio,
    compressAudio,
    quickCompress,
    formatBytes
  };
}

/**
 * 独立的音频压缩函数（非 Composable 版本）
 * 可直接导入使用
 */
export async function compressAudioBlob(
  blob: Blob, 
  options: AudioCompressionOptions = {}
): Promise<Blob> {
  const compressor = useAudioCompressor(options);
  return compressor.compressAudio(blob);
}
