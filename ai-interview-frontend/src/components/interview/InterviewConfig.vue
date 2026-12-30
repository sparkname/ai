<script setup lang="ts">
import type { InterviewConfig } from '../../types/interview';
import { INTERVIEW_TOPICS, COMPANIES } from '../../types/interview';

const props = defineProps<{
  config: InterviewConfig;
  isConnected: boolean;
}>();

const emit = defineEmits<{
  (e: 'update:config', config: InterviewConfig): void;
  (e: 'connect'): void;
  (e: 'start'): void;
}>();

function updateTopic(topic: string) {
  emit('update:config', { ...props.config, topic });
}

function updateCompany(company: string) {
  emit('update:config', { ...props.config, company });
}

function updatePosition(position: string) {
  emit('update:config', { ...props.config, position });
}

function updateDifficulty(difficulty: InterviewConfig['difficulty']) {
  emit('update:config', { ...props.config, difficulty });
}

function handleConnect() {
  emit('connect');
}

function handleStart() {
  emit('start');
}

const difficultyLabel: Record<string, string> = {
  EASY: '简单',
  MEDIUM: '中等',
  HARD: '困难',
}
</script>

<template>
  <!-- 配置面板 - 未连接状态 -->
  <div v-if="!isConnected" class="config-panel glass">
    <h2>🎤 开始你的模拟面试</h2>
    <p class="config-desc">选择面试方向和目标公司，AI 面试官将为你量身定制面试问题</p>
    
    <div class="form-group">
      <label>面试方向</label>
      <select 
        :value="config.topic" 
        @change="updateTopic(($event.target as HTMLSelectElement).value)"
        class="form-input"
      >
        <option v-for="topic in INTERVIEW_TOPICS" :key="topic.id" :value="topic.name">
          {{ topic.icon }} {{ topic.name }}
        </option>
      </select>
    </div>
    
    <div class="form-group">
      <label>目标公司</label>
      <select 
        :value="config.company" 
        @change="updateCompany(($event.target as HTMLSelectElement).value)"
        class="form-input"
      >
        <option v-for="company in COMPANIES" :key="company.id" :value="company.name">
          {{ company.name }}
        </option>
      </select>
    </div>

    <div class="form-group">
      <label>目标职位</label>
      <input
        :value="config.position || ''"
        @input="updatePosition(($event.target as HTMLInputElement).value)"
        class="form-input"
        placeholder="例如：Java 开发工程师"
      />
    </div>

    <div class="form-group">
      <label>面试难度</label>
      <select
        :value="config.difficulty || 'MEDIUM'"
        @change="updateDifficulty(($event.target as HTMLSelectElement).value as InterviewConfig['difficulty'])"
        class="form-input"
      >
        <option value="EASY">简单</option>
        <option value="MEDIUM">中等</option>
        <option value="HARD">困难</option>
      </select>
    </div>
    
    <button @click="handleConnect" class="btn btn-primary btn-large">
      <span>🚀</span>
      连接面试官
    </button>
  </div>

  <!-- 等待开始状态 -->
  <div v-else class="config-panel glass">
    <h2>✅ 连接成功</h2>
    <p class="config-desc">面试官已就位，准备好了吗？</p>
    
    <div class="interview-info">
      <div class="info-item">
        <span class="info-label">方向</span>
        <span class="info-value">{{ config.topic }}</span>
      </div>
      <div class="info-item">
        <span class="info-label">公司</span>
        <span class="info-value">{{ config.company }}</span>
      </div>
      <div class="info-item">
        <span class="info-label">职位</span>
        <span class="info-value">{{ config.position || '软件工程师' }}</span>
      </div>
      <div class="info-item">
        <span class="info-label">难度</span>
        <span class="info-value">{{ difficultyLabel[config.difficulty || 'MEDIUM'] }}</span>
      </div>
    </div>
    
    <button @click="handleStart" class="btn btn-primary btn-large">
      <span>🎬</span>
      开始面试
    </button>
  </div>
</template>

<style scoped>
.config-panel {
  padding: 2rem;
  border-radius: 1.5rem;
  text-align: center;
  margin-top: 2rem;
  background: var(--color-bg-glass, rgba(255, 255, 255, 0.05));
  backdrop-filter: blur(10px);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.config-panel h2 {
  font-size: 1.75rem;
  margin-bottom: 1rem;
}

.config-desc {
  color: var(--color-text-secondary, #9ca3af);
  margin-bottom: 2rem;
}

.form-group {
  text-align: left;
  margin-bottom: 1.5rem;
}

.form-group label {
  display: block;
  margin-bottom: 0.5rem;
  font-weight: 500;
  color: var(--color-text-secondary, #9ca3af);
}

.form-input {
  width: 100%;
  padding: 1rem;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 0.5rem;
  background: var(--color-bg-secondary, rgba(0, 0, 0, 0.2));
  color: var(--color-text-primary, #fff);
  font-size: 1rem;
  font-family: inherit;
  cursor: pointer;
}

.form-input:focus {
  outline: none;
  border-color: var(--color-accent-primary, #6366f1);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.2);
}

.form-input option {
  background: #1a1a2e;
  color: #fff;
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  padding: 0.75rem 1.5rem;
  border-radius: 0.5rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
  border: none;
}

.btn-primary {
  background: var(--color-accent-gradient, linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%));
  color: white;
}

.btn-primary:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 20px rgba(99, 102, 241, 0.4);
}

.btn-large {
  width: 100%;
  padding: 1rem;
  font-size: 1.125rem;
  margin-top: 1rem;
}

.interview-info {
  display: flex;
  gap: 2rem;
  justify-content: center;
  margin-bottom: 1.5rem;
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
}

.info-label {
  font-size: 0.75rem;
  color: var(--color-text-muted, #6b7280);
  text-transform: uppercase;
  letter-spacing: 0.05em;
}

.info-value {
  font-weight: 600;
  color: var(--color-accent-primary, #6366f1);
}

@media (max-width: 768px) {
  .config-panel {
    padding: 1.5rem;
    margin-top: 1rem;
  }
  
  .interview-info {
    flex-direction: column;
    gap: 1rem;
  }
}
</style>
