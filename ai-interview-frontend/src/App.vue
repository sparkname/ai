<script setup lang="ts">
import { onMounted } from 'vue';
// 使用新的重构版 InterviewRoom
import InterviewRoom from './components/interview/InterviewRoom.vue';
import Login from './components/Login.vue';
import { auth } from './auth';

onMounted(() => {
  auth.init();
});

function handleLoginSuccess() {
  // Auth state is reactive, so view updates automatically
}
</script>

<template>
  <div class="app-container">
    <Login v-if="!auth.state.isAuthenticated" @login-success="handleLoginSuccess" />
    <InterviewRoom v-else />
  </div>
</template>

<style scoped>
.app-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: 
    radial-gradient(ellipse at 20% 0%, rgba(99, 102, 241, 0.15) 0%, transparent 50%),
    radial-gradient(ellipse at 80% 100%, rgba(139, 92, 246, 0.1) 0%, transparent 50%),
    var(--color-bg-primary);
}
</style>
