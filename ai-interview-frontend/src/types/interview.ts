// types/interview.ts - TypeScript 类型定义

export interface Message {
  id: string;
  role: 'user' | 'ai' | 'system';
  text: string;
  time: string;
  audioUrl?: string;
}

export interface InterviewConfig {
  topic: string;
  company: string;
  position?: string;
  difficulty?: 'EASY' | 'MEDIUM' | 'HARD';
}

export interface Evaluation {
  overallScore: number;
  technicalScore: number;
  communicationScore: number;
  problemSolvingScore: number;
  strengths: string;
  weaknesses: string;
  suggestions: string;
  detailedFeedback: string;
}

export type InterviewStatus = 
  | 'idle' 
  | 'connecting' 
  | 'connected' 
  | 'recording' 
  | 'recognizing' 
  | 'thinking' 
  | 'speaking';

// 面试方向选项
export const INTERVIEW_TOPICS = [
  { id: 'java-backend', name: 'Java 后端开发', icon: '☕' },
  { id: 'frontend', name: '前端开发', icon: '🎨' },
  { id: 'python', name: 'Python 开发', icon: '🐍' },
  { id: 'golang', name: 'Go 开发', icon: '🔵' },
  { id: 'devops', name: 'DevOps 运维', icon: '🔧' },
  { id: 'algorithm', name: '算法与数据结构', icon: '📊' },
  { id: 'system-design', name: '系统设计', icon: '🏗️' },
  { id: 'database', name: '数据库', icon: '💾' },
  { id: 'network', name: '计算机网络', icon: '🌐' },
  { id: 'ai-ml', name: 'AI/机器学习', icon: '🤖' },
  { id: 'product', name: '产品经理', icon: '📱' },
] as const;

// 目标公司选项
export const COMPANIES = [
  { id: 'alibaba', name: '阿里巴巴', style: 'tech-giant' },
  { id: 'tencent', name: '腾讯', style: 'tech-giant' },
  { id: 'bytedance', name: '字节跳动', style: 'tech-giant' },
  { id: 'meituan', name: '美团', style: 'internet' },
  { id: 'baidu', name: '百度', style: 'tech-giant' },
  { id: 'huawei', name: '华为', style: 'tech-giant' },
  { id: 'generic', name: '某互联网公司', style: 'general' },
] as const;

// WebSocket 消息类型
export interface WSMessage {
  type: string;
  [key: string]: any;
}

export interface WSConnectedMessage extends WSMessage {
  type: 'connected';
}

export interface WSStatusMessage extends WSMessage {
  type: 'status';
  status: InterviewStatus;
}

export interface WSTextMessage extends WSMessage {
  type: 'user_text' | 'ai_text';
  text: string;
}

export interface WSErrorMessage extends WSMessage {
  type: 'error';
  message: string;
}

export interface WSInterviewEndedMessage extends WSMessage {
  type: 'interview_ended';
  message: string;
  recordId?: number;
  evaluationPending?: boolean;
}
