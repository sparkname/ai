
<script setup lang="ts">
import { ref } from 'vue';
import { auth } from '../auth';

const isRegister = ref(false);
const username = ref('');
const password = ref('');
const email = ref('');
const error = ref('');
const loading = ref(false);

const emit = defineEmits(['login-success']);

function toggleMode() {
  isRegister.value = !isRegister.value;
  error.value = '';
}

async function handleSubmit() {
  error.value = '';
  loading.value = true;
  console.log('Attempting', isRegister.value ? 'register' : 'login', 'for user:', username.value);
  try {
    if (isRegister.value) {
      await auth.register(username.value, password.value, email.value);
      console.log('Register successful, auth state:', auth.state);
      // 注册成功后自动登录，直接进入面试室
      emit('login-success');
    } else {
      await auth.login(username.value, password.value);
      console.log('Login successful, auth state:', auth.state);
      emit('login-success');
    }
  } catch (e: any) {
    console.error('Auth error:', e);
    error.value = e.message || '请求失败，请稍后重试';
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-container glass">
    <div class="login-header">
      <h2>{{ isRegister ? '创建账号' : '欢迎回来' }}</h2>
      <p>{{ isRegister ? '注册后即可开始模拟面试' : '登录后继续你的面试练习' }}</p>
    </div>

    <form @submit.prevent="handleSubmit" class="login-form">
      <div class="form-group">
        <label for="username">用户名</label>
        <input id="username" v-model="username" name="username" type="text" required placeholder="请输入用户名" autocomplete="username" />
      </div>
      
      <div v-if="isRegister" class="form-group">
        <label for="email">邮箱（可选）</label>
        <input id="email" v-model="email" name="email" type="email" placeholder="请输入邮箱" autocomplete="email" />
      </div>

      <div class="form-group">
        <label for="password">密码</label>
        <input id="password" v-model="password" name="password" type="password" required placeholder="请输入密码" autocomplete="current-password" />
      </div>

      <div v-if="error" class="error-msg" role="alert">{{ error }}</div>

      <button type="submit" class="btn btn-primary" :disabled="loading">
        {{ loading ? '处理中...' : (isRegister ? '注册' : '登录') }}
      </button>

      <div class="switch-mode">
        <span @click="toggleMode">
          {{ isRegister ? '已有账号？去登录' : '还没有账号？去注册' }}
        </span>
      </div>
    </form>
  </div>
</template>

<style scoped>
.login-container {
  width: 100%;
  max-width: 400px;
  padding: var(--spacing-xl);
  border-radius: var(--radius-lg);
  display: flex;
  flex-direction: column;
  gap: var(--spacing-lg);
  animation: fadeIn 0.5s ease-out;
}

.login-header h2 {
  font-size: 2rem;
  margin-bottom: var(--spacing-xs);
  background: var(--color-accent-gradient);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}

.login-header p {
  color: var(--color-text-secondary);
  font-size: 0.9rem;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-md);
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-xs);
}

.form-group label {
  font-size: 0.9rem;
  color: var(--color-text-secondary);
}

.form-group input {
  padding: var(--spacing-md);
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: var(--radius-md);
  color: white;
  font-size: 1rem;
  transition: all 0.3s ease;
}

.form-group input:focus {
  outline: none;
  border-color: var(--color-accent-primary);
  box-shadow: 0 0 0 2px rgba(99, 102, 241, 0.2);
  background: rgba(255, 255, 255, 0.1);
}

.btn {
  margin-top: var(--spacing-sm);
  width: 100%;
}

.switch-mode {
  text-align: center;
  font-size: 0.9rem;
  color: var(--color-text-secondary);
  cursor: pointer;
  transition: color 0.3s;
}

.switch-mode span:hover {
  color: var(--color-accent-primary);
  text-decoration: underline;
}

.error-msg {
  color: var(--color-error);
  font-size: 0.9rem;
  text-align: center;
}
</style>
