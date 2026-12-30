// stores/interview.ts - Pinia 状态管理
import { defineStore } from 'pinia';
import type { Message, InterviewConfig, Evaluation, InterviewStatus } from '../types/interview';

interface InterviewState {
  status: InterviewStatus;
  messages: Message[];
  config: InterviewConfig;
  evaluation: Evaluation | null;
  isConnected: boolean;
  isRecording: boolean;
  isHandsFree: boolean;
  showConfig: boolean;
  showEvaluation: boolean;
  evaluationRecordId: number | null;
}

let messageIdCounter = 0;

export const useInterviewStore = defineStore('interview', {
  state: (): InterviewState => ({
    status: 'idle',
    messages: [],
    config: { 
      topic: 'Java 后端开发', 
      company: '阿里巴巴',
      position: '软件工程师',
      difficulty: 'MEDIUM'
    },
    evaluation: null,
    isConnected: false,
    isRecording: false,
    isHandsFree: true,
    showConfig: true,
    showEvaluation: false,
    evaluationRecordId: null,
  }),
  
  getters: {
    statusText: (state): string => {
      const statusMap: Record<InterviewStatus, string> = {
        idle: '未连接',
        connecting: '连接中...',
        connected: '等待中',
        recording: '🎤 录音中...',
        recognizing: '🔍 识别中...',
        thinking: '🧠 思考中...',
        speaking: '🔊 回答中...'
      };
      return statusMap[state.status] || state.status;
    },
    
    canRecord: (state): boolean => {
      return state.isConnected && 
             state.status !== 'recognizing' && 
             state.status !== 'thinking';
    },
    
    isSpeaking: (state): boolean => {
      return state.status === 'speaking';
    }
  },
  
  actions: {
    addMessage(role: Message['role'], text: string, audioUrl?: string) {
      const time = new Date().toLocaleTimeString('zh-CN', { 
        hour: '2-digit', 
        minute: '2-digit' 
      });
      
      this.messages.push({
        id: `msg-${++messageIdCounter}`,
        role,
        text,
        time,
        audioUrl
      });
    },
    
    // 用于打字机效果 - 更新最后一条消息的文本
    updateLastMessageText(text: string) {
      const lastMessage = this.messages[this.messages.length - 1];
      if (lastMessage) {
        lastMessage.text = text;
      }
    },
    
    setStatus(status: InterviewStatus) {
      this.status = status;
    },
    
    setConnected(connected: boolean) {
      this.isConnected = connected;
      if (!connected) {
        this.status = 'idle';
      }
    },
    
    setRecording(recording: boolean) {
      this.isRecording = recording;
    },
    
    toggleHandsFree() {
      this.isHandsFree = !this.isHandsFree;
    },
    
    setConfig(config: Partial<InterviewConfig>) {
      this.config = { ...this.config, ...config };
    },
    
    setShowConfig(show: boolean) {
      this.showConfig = show;
    },
    
    setEvaluation(evaluation: Evaluation | null, recordId?: number) {
      this.evaluation = evaluation;
      if (recordId !== undefined) {
        this.evaluationRecordId = recordId;
      }
    },
    
    showEvaluationModal(recordId: number) {
      this.evaluationRecordId = recordId;
      this.showEvaluation = true;
    },
    
    closeEvaluationModal() {
      this.showEvaluation = false;
      this.evaluationRecordId = null;
    },
    
    reset() {
      this.messages = [];
      this.status = 'idle';
      this.evaluation = null;
      this.isConnected = false;
      this.isRecording = false;
      this.showConfig = true;
      this.showEvaluation = false;
      this.evaluationRecordId = null;
    },
    
    // 面试结束后重置
    endInterview() {
      this.showConfig = true;
      this.messages = [];
    }
  }
});
