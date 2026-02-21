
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
    error.value = e.message || 'An error occurred';
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-container glass">
    <div class="login-header">
      <h2>{{ isRegister ? 'Join the Future' : 'Welcome Back' }}</h2>
      <p>{{ isRegister ? 'Create your account to start' : 'Login to continue your interview journey' }}</p>
    </div>

    <form @submit.prevent="handleSubmit" class="login-form">
      <div class="form-group">
        <label>Username</label>
        <input v-model="username" type="text" required placeholder="Enter your username" />
      </div>
      
      <div v-if="isRegister" class="form-group">
        <label>Email (Optional)</label>
        <input v-model="email" type="email" placeholder="Enter your email" />
      </div>

      <div class="form-group">
        <label>Password</label>
        <input v-model="password" type="password" required placeholder="Enter your password" />
      </div>

      <div v-if="error" class="error-msg">{{ error }}</div>

      <button type="submit" class="btn btn-primary" :disabled="loading">
        {{ loading ? 'Processing...' : (isRegister ? 'Sign Up' : 'Login') }}
      </button>

      <div class="switch-mode">
        <span @click="isRegister = !isRegister">
          {{ isRegister ? 'Already have an account? Login' : "Don't have an account? Sign Up" }}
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
