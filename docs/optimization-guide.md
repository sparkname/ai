# AI 模拟面试系统 - 项目优化与完善指南 📋

> 这是早期优化建议，部分内容已经落地或过时。当前部署请以 [docs/deploy.md](deploy.md) 为准。

> 生成日期: 2026年1月31日  
> 项目架构: Spring Boot + Vue 3 + Python FastAPI

---

## 目录

1. [项目概况评估](#1-项目概况评估)
2. [安全性优化](#2-安全性优化-高优先级)
3. [后端架构优化](#3-后端架构优化)
4. [前端优化](#4-前端优化)
5. [Python 微服务优化](#5-python-微服务优化)
6. [数据库与持久化](#6-数据库与持久化)
7. [性能优化](#7-性能优化)
8. [用户体验增强](#8-用户体验增强)
9. [测试与质量保障](#9-测试与质量保障)
10. [运维与部署](#10-运维与部署)
11. [功能扩展建议](#11-功能扩展建议)
12. [实施路线图](#12-实施路线图)

---

## 1. 项目概况评估

### 1.1 当前架构优点 ✅

| 方面 | 评价 |
|------|------|
| 微服务架构 | 前端、后端、Python服务分离清晰 |
| 技术选型 | Spring Boot 3.2 + Vue 3 + FastAPI 现代化栈 |
| 实时通信 | WebSocket 实现语音对话，体验流畅 |
| 认证系统 | JWT + Spring Security 完整认证链 |
| AI 集成 | 支持多 LLM 提供商（DeepSeek/SiliconFlow） |

### 1.2 待改进区域 ⚠️

| 类别 | 问题 | 优先级 |
|------|------|--------|
| 安全 | API Key 硬编码在代码中 | 🔴 高 |
| 安全 | CORS 配置过于宽松 | 🔴 高 |
| 性能 | WebSocket 缺少心跳机制 | 🟡 中 |
| 可靠性 | 缺少完善的异常处理和重试机制 | 🟡 中 |
| 测试 | 缺少单元测试和集成测试 | 🟡 中 |
| 可维护性 | 配置管理不够灵活 | 🟢 低 |

---

## 2. 安全性优化 (高优先级)

### 2.1 ❌ 问题：API Key 硬编码

**当前问题**：
```yaml
# application.yml 中直接暴露了 API Key
llm:
  api-key: YOUR_SILICONFLOW_API_KEY_HERE
```

```python
# main.py 中同样硬编码
SILICONFLOW_API_KEY = "YOUR_SILICONFLOW_API_KEY_HERE"
GROQ_API_KEY = "YOUR_GROQ_API_KEY_HERE"
```

**✅ 解决方案**：

1. **使用环境变量**
```yaml
# application.yml
llm:
  api-key: ${LLM_API_KEY:}  # 从环境变量读取，无默认值
```

```python
# main.py
import os
SILICONFLOW_API_KEY = os.getenv("SILICONFLOW_API_KEY")
GROQ_API_KEY = os.getenv("GROQ_API_KEY")

if not SILICONFLOW_API_KEY:
    raise ValueError("SILICONFLOW_API_KEY environment variable is required")
```

2. **创建环境配置文件**
```bash
# .env.example (提交到 Git)
LLM_API_KEY=your-api-key-here
SILICONFLOW_API_KEY=your-siliconflow-key
GROQ_API_KEY=your-groq-key
JWT_SECRET=your-jwt-secret-at-least-256-bits

# .env (添加到 .gitignore)
LLM_API_KEY=sk-actual-key
```

3. **添加 .gitignore 规则**
```gitignore
# 敏感配置
.env
.env.local
**/application-local.yml
```

### 2.2 ❌ 问题：JWT Secret 不安全

**当前问题**：
```yaml
jwt:
  secret: ${JWT_SECRET:ai-interview-secret-key-must-be-at-least-256-bits-long-for-hs256}
```

**✅ 解决方案**：

1. **生成强密钥**
```bash
# PowerShell 生成随机密钥
[Convert]::ToBase64String((1..64 | ForEach-Object { Get-Random -Maximum 256 }))
```

2. **配置优化**
```yaml
jwt:
  secret: ${JWT_SECRET}  # 必须从环境变量获取，不提供默认值
  expiration: ${JWT_EXPIRATION:86400000}  # 24小时
  refresh-expiration: ${JWT_REFRESH_EXPIRATION:604800000}  # 7天
```

### 2.3 ❌ 问题：CORS 配置过于宽松

**当前问题**：
```java
// SecurityConfig.java
configuration.setAllowedOrigins(Arrays.asList(
    "http://localhost:5173",
    "http://localhost:3000",
    // ...
));

// Python main.py
allow_origins=["*"]  // 允许所有来源
```

**✅ 解决方案**：

```java
// SecurityConfig.java
@Value("${cors.allowed-origins}")
private String allowedOrigins;

@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(Arrays.asList(allowedOrigins.split(",")));
    configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(Arrays.asList(
        "Authorization", "Content-Type", "X-Requested-With"
    ));
    configuration.setAllowCredentials(true);
    configuration.setMaxAge(3600L);
    // ...
}
```

```yaml
# application.yml
cors:
  allowed-origins: ${CORS_ORIGINS:http://localhost:5173}

# application-prod.yml
cors:
  allowed-origins: https://your-domain.com
```

### 2.4 增强输入验证

**添加请求验证**：

```java
// 添加依赖 pom.xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>

// AuthController.java
@PostMapping("/register")
public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
    // ...
}

// RegisterRequest.java
public record RegisterRequest(
    @NotBlank @Size(min = 3, max = 50) String username,
    @NotBlank @Size(min = 6, max = 100) String password,
    @Email @Size(max = 100) String email
) {}
```

---

## 3. 后端架构优化

### 3.1 WebSocket 心跳机制

**问题**：当前缺少心跳，连接可能意外断开

**解决方案**：

```java
// WebSocketConfig.java
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(interviewWebSocketHandler(), "/ws/interview")
                .setAllowedOrigins("*");
    }
    
    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxSessionIdleTimeout(300000L);  // 5分钟
        container.setMaxTextMessageBufferSize(64 * 1024);
        container.setMaxBinaryMessageBufferSize(10 * 1024 * 1024);
        return container;
    }
}

// InterviewWebSocketHandler.java - 添加心跳处理
@Override
protected void handleTextMessage(WebSocketSession session, TextMessage message) {
    // ...
    switch (type) {
        case "ping":
            sendMessage(session, Map.of("type", "pong", "timestamp", System.currentTimeMillis()));
            break;
        // ...
    }
}
```

**前端心跳**：
```typescript
// InterviewRoom.vue
let heartbeatInterval: number | null = null;

function startHeartbeat() {
  heartbeatInterval = setInterval(() => {
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ type: 'ping' }));
    }
  }, 30000); // 30秒
}

function stopHeartbeat() {
  if (heartbeatInterval) {
    clearInterval(heartbeatInterval);
    heartbeatInterval = null;
  }
}
```

### 3.2 异步处理与线程池优化

```java
// AsyncConfig.java
@Configuration
@EnableAsync
public class AsyncConfig {
    
    @Bean("aiTaskExecutor")
    public Executor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("ai-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}

// EvaluationService.java
@Async("aiTaskExecutor")
public CompletableFuture<InterviewEvaluation> generateEvaluationAsync(Long recordId) {
    return CompletableFuture.completedFuture(generateEvaluation(recordId));
}
```

### 3.3 统一异常处理

```java
// GlobalExceptionHandler.java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException e) {
        log.warn("参数错误: {}", e.getMessage());
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("BAD_REQUEST", e.getMessage()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(new ErrorResponse("UNAUTHORIZED", "认证失败"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception e) {
        log.error("系统错误", e);
        return ResponseEntity.internalServerError()
            .body(new ErrorResponse("INTERNAL_ERROR", "服务暂时不可用"));
    }
}

public record ErrorResponse(String code, String message) {}
```

### 3.4 服务层优化 - 添加重试机制

```java
// 添加依赖
<dependency>
    <groupId>org.springframework.retry</groupId>
    <artifactId>spring-retry</artifactId>
</dependency>

// LLMService.java
@Retryable(
    value = {WebClientException.class},
    maxAttempts = 3,
    backoff = @Backoff(delay = 1000, multiplier = 2)
)
public String chat(String systemPrompt, List<Map<String, String>> conversationHistory) {
    // ...
}

@Recover
public String chatFallback(WebClientException e, String systemPrompt, 
                           List<Map<String, String>> conversationHistory) {
    log.error("LLM 调用失败，已重试多次", e);
    return "抱歉，AI 服务暂时不可用，请稍后再试。";
}
```

---

## 4. 前端优化

### 4.1 状态管理优化

**问题**：当前使用分散的 ref 管理状态

**解决方案**：引入 Pinia 状态管理

```typescript
// stores/interview.ts
import { defineStore } from 'pinia';

interface InterviewState {
  status: 'idle' | 'connecting' | 'connected' | 'recording' | 'thinking' | 'speaking';
  messages: Message[];
  config: InterviewConfig;
  evaluation: Evaluation | null;
}

export const useInterviewStore = defineStore('interview', {
  state: (): InterviewState => ({
    status: 'idle',
    messages: [],
    config: { topic: 'Java 后端开发', company: '阿里巴巴' },
    evaluation: null,
  }),
  
  actions: {
    addMessage(message: Message) {
      this.messages.push({
        ...message,
        time: new Date().toLocaleTimeString()
      });
    },
    
    setStatus(status: InterviewState['status']) {
      this.status = status;
    },
    
    reset() {
      this.messages = [];
      this.status = 'idle';
      this.evaluation = null;
    }
  }
});
```

### 4.2 错误处理增强

```typescript
// composables/useWebSocket.ts
import { ref, onUnmounted } from 'vue';

export function useWebSocket(url: string) {
  const ws = ref<WebSocket | null>(null);
  const isConnected = ref(false);
  const error = ref<string | null>(null);
  const reconnectAttempts = ref(0);
  const maxReconnectAttempts = 5;

  function connect(token: string) {
    try {
      ws.value = new WebSocket(`${url}?token=${token}`);
      
      ws.value.onopen = () => {
        isConnected.value = true;
        reconnectAttempts.value = 0;
        error.value = null;
      };
      
      ws.value.onclose = (event) => {
        isConnected.value = false;
        if (!event.wasClean && reconnectAttempts.value < maxReconnectAttempts) {
          setTimeout(() => {
            reconnectAttempts.value++;
            connect(token);
          }, Math.min(1000 * Math.pow(2, reconnectAttempts.value), 30000));
        }
      };
      
      ws.value.onerror = () => {
        error.value = '连接失败，正在重试...';
      };
    } catch (e) {
      error.value = '无法建立连接';
    }
  }

  function disconnect() {
    ws.value?.close();
  }

  onUnmounted(() => disconnect());

  return { ws, isConnected, error, connect, disconnect };
}
```

### 4.3 组件拆分建议

当前 `InterviewRoom.vue` 有 949 行，建议拆分：

```
components/
├── interview/
│   ├── InterviewRoom.vue          # 主容器 (~150行)
│   ├── InterviewHeader.vue        # 顶部导航和状态
│   ├── InterviewConfig.vue        # 面试配置表单
│   ├── MessageList.vue            # 消息列表
│   ├── MessageItem.vue            # 单条消息
│   ├── RecordButton.vue           # 录音按钮
│   ├── AudioPlayer.vue            # 音频播放器
│   └── StatusIndicator.vue        # 状态指示器
├── AudioVisualizer.vue
├── EvaluationResult.vue
└── Login.vue
```

### 4.4 添加 Loading 和错误边界

```vue
<!-- components/LoadingOverlay.vue -->
<template>
  <div v-if="loading" class="loading-overlay">
    <div class="spinner"></div>
    <p>{{ message }}</p>
  </div>
</template>

<!-- components/ErrorBoundary.vue -->
<template>
  <div v-if="error" class="error-container">
    <p>{{ error }}</p>
    <button @click="retry">重试</button>
  </div>
  <slot v-else></slot>
</template>
```

### 4.5 TypeScript 类型完善

```typescript
// types/interview.ts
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
```

---

## 5. Python 微服务优化

### 5.1 配置管理改进

```python
# config.py
from pydantic_settings import BaseSettings
from functools import lru_cache

class Settings(BaseSettings):
    # TTS 配置
    tts_voice: str = "zh-CN-YunxiNeural"
    tts_voice_female: str = "zh-CN-XiaoxiaoNeural"
    
    # API Keys (从环境变量读取)
    siliconflow_api_key: str
    groq_api_key: str
    
    # 服务配置
    max_audio_size: int = 25 * 1024 * 1024
    request_timeout: float = 30.0
    
    class Config:
        env_file = ".env"
        env_file_encoding = "utf-8"

@lru_cache()
def get_settings() -> Settings:
    return Settings()

# main.py
from config import get_settings

settings = get_settings()
```

### 5.2 添加请求限流

```python
# main.py
from slowapi import Limiter, _rate_limit_exceeded_handler
from slowapi.util import get_remote_address
from slowapi.errors import RateLimitExceeded

limiter = Limiter(key_func=get_remote_address)
app.state.limiter = limiter
app.add_exception_handler(RateLimitExceeded, _rate_limit_exceeded_handler)

@app.post("/api/tts")
@limiter.limit("10/minute")
async def text_to_speech(request: Request, tts_request: TTSRequest):
    # ...

@app.post("/api/stt")
@limiter.limit("20/minute")
async def speech_to_text(request: Request, audio: UploadFile = File(...)):
    # ...
```

### 5.3 添加健康检查增强

```python
# main.py
@app.get("/health", response_model=HealthResponse)
async def health_check():
    """健康检查端点"""
    services = {
        "tts": await check_tts_service(),
        "stt": await check_stt_service(),
    }
    
    all_healthy = all(s["status"] == "healthy" for s in services.values())
    
    return HealthResponse(
        status="healthy" if all_healthy else "degraded",
        timestamp=datetime.now().isoformat(),
        services=services
    )

async def check_tts_service() -> dict:
    try:
        # 简单测试 TTS
        async with httpx.AsyncClient(timeout=5.0) as client:
            response = await client.get("https://api.siliconflow.cn/health")
            return {"status": "healthy", "latency_ms": response.elapsed.total_seconds() * 1000}
    except Exception as e:
        return {"status": "unhealthy", "error": str(e)}

async def check_stt_service() -> dict:
    try:
        async with httpx.AsyncClient(timeout=5.0) as client:
            response = await client.get("https://api.groq.com/health")
            return {"status": "healthy", "latency_ms": response.elapsed.total_seconds() * 1000}
    except Exception as e:
        return {"status": "unhealthy", "error": str(e)}
```

### 5.4 添加日志记录

```python
# main.py
import logging
from logging.handlers import RotatingFileHandler

# 配置日志
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s',
    handlers=[
        RotatingFileHandler('app.log', maxBytes=10*1024*1024, backupCount=5),
        logging.StreamHandler()
    ]
)
logger = logging.getLogger(__name__)

@app.post("/api/stt")
async def speech_to_text(audio: UploadFile = File(...)):
    start_time = time.time()
    logger.info(f"STT request received: {audio.filename}, size: {audio.size}")
    
    try:
        # ... 处理逻辑
        logger.info(f"STT completed in {time.time() - start_time:.2f}s")
    except Exception as e:
        logger.error(f"STT failed: {e}", exc_info=True)
        raise
```

---

## 6. 数据库与持久化

### 6.1 生产环境数据库配置

```yaml
# application-prod.yml
spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:ai_interview}?useSSL=true&serverTimezone=Asia/Shanghai
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
  
  jpa:
    database-platform: org.hibernate.dialect.MySQL8Dialect
    hibernate:
      ddl-auto: validate  # 生产环境不自动修改表结构
    properties:
      hibernate:
        format_sql: false
        jdbc:
          batch_size: 50
```

### 6.2 添加数据库索引

```sql
-- schema.sql 或 V1__add_indexes.sql (Flyway)
CREATE INDEX idx_interview_records_user_id ON interview_records(user_id);
CREATE INDEX idx_interview_records_created_at ON interview_records(created_at);
CREATE INDEX idx_interview_records_status ON interview_records(status);
CREATE INDEX idx_interview_messages_record_id ON interview_messages(record_id);
CREATE INDEX idx_users_username ON users(username);
```

### 6.3 数据库版本管理 (Flyway)

```xml
<!-- pom.xml -->
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-mysql</artifactId>
</dependency>
```

```yaml
# application.yml
spring:
  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
```

---

## 7. 性能优化

### 7.1 缓存策略

```java
// CacheConfig.java
@Configuration
@EnableCaching
public class CacheConfig {
    
    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(10))
            .maximumSize(1000));
        return cacheManager;
    }
}

// EvaluationService.java
@Cacheable(value = "evaluations", key = "#recordId")
public InterviewEvaluation getEvaluation(Long recordId) {
    return evaluationRepository.findByRecordId(recordId).orElse(null);
}
```

### 7.2 数据库查询优化

```java
// InterviewRecordRepository.java
public interface InterviewRecordRepository extends JpaRepository<InterviewRecord, Long> {
    
    // 使用 EntityGraph 避免 N+1 问题
    @EntityGraph(attributePaths = {"messages", "evaluation"})
    Optional<InterviewRecord> findByIdWithMessages(Long id);
    
    // 分页查询
    @Query("SELECT r FROM InterviewRecord r WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    Page<InterviewRecord> findByUserIdPaged(@Param("userId") Long userId, Pageable pageable);
    
    // 投影查询 - 只返回需要的字段
    @Query("SELECT new com.interview.dto.RecordSummary(r.id, r.topic, r.company, r.createdAt, r.status) " +
           "FROM InterviewRecord r WHERE r.user.id = :userId")
    List<RecordSummary> findSummariesByUserId(@Param("userId") Long userId);
}
```

### 7.3 前端资源优化

```typescript
// vite.config.ts
import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import compression from 'vite-plugin-compression';

export default defineConfig({
  plugins: [
    vue(),
    compression({
      algorithm: 'gzip',
      ext: '.gz',
    }),
  ],
  build: {
    rollupOptions: {
      output: {
        manualChunks: {
          'vendor': ['vue'],
          'audio': ['./src/composables/useAudio.ts'],
        }
      }
    },
    chunkSizeWarningLimit: 500,
  }
});
```

### 7.4 音频数据优化

```typescript
// 前端：压缩音频再发送
async function compressAudio(blob: Blob): Promise<Blob> {
  // 使用 AudioContext 重新采样
  const audioContext = new AudioContext({ sampleRate: 16000 });
  const arrayBuffer = await blob.arrayBuffer();
  const audioBuffer = await audioContext.decodeAudioData(arrayBuffer);
  
  // 转换为更小的格式
  // ... 实现压缩逻辑
}
```

---

## 8. 用户体验增强

### 8.1 面试方向扩展

```typescript
// types/interview.ts
export const INTERVIEW_TOPICS = [
  { id: 'java-backend', name: 'Java 后端开发', icon: '☕' },
  { id: 'frontend', name: '前端开发', icon: '🎨' },
  { id: 'python', name: 'Python 开发', icon: '🐍' },
  { id: 'golang', name: 'Go 开发', icon: '🔵' },
  { id: 'devops', name: 'DevOps 运维', icon: '🔧' },
  { id: 'algorithm', name: '算法与数据结构', icon: '📊' },
  { id: 'system-design', name: '系统设计', icon: '🏗️' },
  { id: 'database', name: '数据库', icon: '💾' },
  { id: 'ai-ml', name: 'AI/机器学习', icon: '🤖' },
  { id: 'product', name: '产品经理', icon: '📱' },
] as const;

export const COMPANIES = [
  { id: 'alibaba', name: '阿里巴巴', style: 'tech-giant' },
  { id: 'tencent', name: '腾讯', style: 'tech-giant' },
  { id: 'bytedance', name: '字节跳动', style: 'tech-giant' },
  { id: 'meituan', name: '美团', style: 'internet' },
  { id: 'generic', name: '通用面试', style: 'general' },
] as const;
```

### 8.2 面试进度指示

```vue
<!-- components/InterviewProgress.vue -->
<template>
  <div class="interview-progress">
    <div class="progress-bar" :style="{ width: `${progress}%` }"></div>
    <div class="progress-info">
      <span>已回答 {{ answeredCount }} 个问题</span>
      <span>预计还需 {{ estimatedTime }} 分钟</span>
    </div>
  </div>
</template>
```

### 8.3 快捷键支持

```typescript
// composables/useKeyboard.ts
import { onMounted, onUnmounted } from 'vue';

export function useKeyboardShortcuts(handlers: Record<string, () => void>) {
  function handleKeydown(event: KeyboardEvent) {
    // 空格键：开始/停止录音
    if (event.code === 'Space' && !event.repeat) {
      event.preventDefault();
      handlers.toggleRecord?.();
    }
    
    // Escape：停止 AI 播放
    if (event.code === 'Escape') {
      handlers.stopPlaying?.();
    }
    
    // Ctrl+Enter：结束面试
    if (event.ctrlKey && event.code === 'Enter') {
      handlers.endInterview?.();
    }
  }

  onMounted(() => window.addEventListener('keydown', handleKeydown));
  onUnmounted(() => window.removeEventListener('keydown', handleKeydown));
}
```

### 8.4 移动端适配

```css
/* style.css */
@media (max-width: 768px) {
  .interview-room {
    padding: 1rem;
  }
  
  .message-list {
    max-height: 50vh;
  }
  
  .record-button {
    width: 80px;
    height: 80px;
    font-size: 2rem;
  }
  
  .config-panel {
    flex-direction: column;
  }
}

/* 触摸设备优化 */
@media (hover: none) {
  .record-button {
    -webkit-tap-highlight-color: transparent;
  }
}
```

---

## 9. 测试与质量保障

### 9.1 后端单元测试

```java
// LLMServiceTest.java
@SpringBootTest
@ActiveProfiles("test")
class LLMServiceTest {

    @Autowired
    private LLMService llmService;

    @MockBean
    private WebClient webClient;

    @Test
    void chat_ShouldReturnResponse_WhenApiCallSucceeds() {
        // Given
        String systemPrompt = "你是面试官";
        List<Map<String, String>> history = List.of(
            Map.of("role", "user", "content", "你好")
        );
        
        // When
        String response = llmService.chat(systemPrompt, history);
        
        // Then
        assertThat(response).isNotBlank();
    }

    @Test
    void chat_ShouldReturnFallback_WhenApiCallFails() {
        // Given - mock API failure
        
        // When
        String response = llmService.chat("prompt", List.of());
        
        // Then
        assertThat(response).contains("抱歉");
    }
}
```

### 9.2 前端测试

```typescript
// __tests__/InterviewRoom.spec.ts
import { mount } from '@vue/test-utils';
import { describe, it, expect, vi } from 'vitest';
import InterviewRoom from '../components/InterviewRoom.vue';

describe('InterviewRoom', () => {
  it('should connect to WebSocket on mount', async () => {
    const wrapper = mount(InterviewRoom);
    
    // 验证 WebSocket 连接
    expect(wrapper.vm.isConnected).toBe(false);
  });

  it('should start recording when button is pressed', async () => {
    const wrapper = mount(InterviewRoom);
    const recordButton = wrapper.find('.record-button');
    
    await recordButton.trigger('mousedown');
    
    expect(wrapper.vm.isRecording).toBe(true);
  });
});
```

### 9.3 E2E 测试

```typescript
// e2e/interview.spec.ts (Playwright)
import { test, expect } from '@playwright/test';

test.describe('Interview Flow', () => {
  test('should complete a full interview session', async ({ page }) => {
    // 登录
    await page.goto('http://localhost:5173');
    await page.fill('input[name="username"]', 'testuser');
    await page.fill('input[name="password"]', 'password');
    await page.click('button[type="submit"]');
    
    // 等待面试室加载
    await expect(page.locator('.interview-room')).toBeVisible();
    
    // 开始面试
    await page.click('button:has-text("开始面试")');
    await expect(page.locator('.ai-message')).toBeVisible({ timeout: 30000 });
    
    // 结束面试
    await page.click('button:has-text("结束面试")');
    await expect(page.locator('.evaluation-result')).toBeVisible({ timeout: 60000 });
  });
});
```

### 9.4 Python 测试

```python
# test_main.py
import pytest
from fastapi.testclient import TestClient
from main import app

client = TestClient(app)

def test_health_check():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] in ["healthy", "degraded"]

def test_tts_empty_text():
    response = client.post("/api/tts", json={"text": ""})
    assert response.status_code == 400

def test_tts_valid_text():
    response = client.post("/api/tts", json={"text": "你好"})
    assert response.status_code == 200
    assert response.headers["content-type"] == "audio/mpeg"

@pytest.mark.asyncio
async def test_stt_with_audio():
    # 使用测试音频文件
    with open("test_audio.webm", "rb") as f:
        response = client.post("/api/stt", files={"audio": f})
    assert response.status_code == 200
    assert "text" in response.json()
```

---

## 10. 运维与部署

### 10.1 Docker 化部署

```dockerfile
# ai-interview-backend/Dockerfile
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY target/ai-interview-backend-1.0.0.jar app.jar

ENV JAVA_OPTS="-Xmx512m -Xms256m"
ENV SPRING_PROFILES_ACTIVE=prod

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
```

```dockerfile
# ai-interview-python/Dockerfile
FROM python:3.11-slim

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

EXPOSE 8000

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
```

```dockerfile
# ai-interview-frontend/Dockerfile
FROM node:20-alpine AS builder

WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:alpine
COPY --from=builder /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/nginx.conf
EXPOSE 80
```

### 10.2 Docker Compose

```yaml
# docker-compose.yml
version: '3.8'

services:
  frontend:
    build: ./ai-interview-frontend
    ports:
      - "80:80"
    depends_on:
      - backend
    networks:
      - interview-network

  backend:
    build: ./ai-interview-backend
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=prod
      - LLM_API_KEY=${LLM_API_KEY}
      - JWT_SECRET=${JWT_SECRET}
      - DB_HOST=mysql
      - DB_USERNAME=${DB_USERNAME}
      - DB_PASSWORD=${DB_PASSWORD}
    depends_on:
      - mysql
      - python-service
    networks:
      - interview-network

  python-service:
    build: ./ai-interview-python
    ports:
      - "8000:8000"
    environment:
      - SILICONFLOW_API_KEY=${SILICONFLOW_API_KEY}
      - GROQ_API_KEY=${GROQ_API_KEY}
    networks:
      - interview-network

  mysql:
    image: mysql:8.0
    environment:
      - MYSQL_ROOT_PASSWORD=${MYSQL_ROOT_PASSWORD}
      - MYSQL_DATABASE=ai_interview
    volumes:
      - mysql-data:/var/lib/mysql
    networks:
      - interview-network

volumes:
  mysql-data:

networks:
  interview-network:
    driver: bridge
```

### 10.3 监控与日志

```yaml
# application-prod.yml - 添加 Actuator
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  endpoint:
    health:
      show-details: when-authorized
  metrics:
    export:
      prometheus:
        enabled: true
```

```xml
<!-- pom.xml - 添加 Prometheus 支持 -->
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-registry-prometheus</artifactId>
</dependency>
```

### 10.4 CI/CD Pipeline

```yaml
# .github/workflows/ci.yml
name: CI/CD Pipeline

on:
  push:
    branches: [main, develop]
  pull_request:
    branches: [main]

jobs:
  test-backend:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
      - name: Build and Test
        working-directory: ./ai-interview-backend
        run: mvn clean verify

  test-frontend:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Setup Node.js
        uses: actions/setup-node@v4
        with:
          node-version: '20'
      - name: Install and Test
        working-directory: ./ai-interview-frontend
        run: |
          npm ci
          npm run build

  test-python:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Set up Python
        uses: actions/setup-python@v5
        with:
          python-version: '3.11'
      - name: Install and Test
        working-directory: ./ai-interview-python
        run: |
          pip install -r requirements.txt
          pip install pytest pytest-asyncio
          pytest

  deploy:
    needs: [test-backend, test-frontend, test-python]
    runs-on: ubuntu-latest
    if: github.ref == 'refs/heads/main'
    steps:
      - uses: actions/checkout@v4
      - name: Deploy to Production
        run: echo "Deploy to production server"
```

---

## 11. 功能扩展建议

### 11.1 近期可实现功能 (1-2周)

| 功能 | 描述 | 复杂度 |
|------|------|--------|
| 📝 面试报告导出 | 导出 PDF/Word 格式的面试评估报告 | 中 |
| 🔔 消息通知 | 面试评估完成后发送通知 | 低 |
| 📊 统计仪表盘 | 展示用户面试历史统计 | 中 |
| 🎯 自定义题库 | 用户可添加自己的面试题目 | 中 |

### 11.2 中期功能规划 (1-2月)

| 功能 | 描述 | 复杂度 |
|------|------|--------|
| 👥 模拟群面 | 支持多人同时参与的群面模式 | 高 |
| 📹 视频面试 | 添加视频通话功能 | 高 |
| 🧠 智能推荐 | 根据用户水平推荐面试难度 | 中 |
| 🏆 排行榜 | 展示用户面试得分排行 | 低 |

### 11.3 长期功能规划 (3月+)

| 功能 | 描述 | 复杂度 |
|------|------|--------|
| 🤝 真人面试官 | 连接真人面试官进行模拟 | 高 |
| 📚 学习路径 | 基于面试结果推荐学习资源 | 高 |
| 🏢 企业版 | 企业批量面试和管理功能 | 高 |
| 🌍 多语言 | 支持英语面试 | 中 |

---

## 12. 实施路线图

### Phase 1: 安全加固 (第1周) 🔴 优先级最高

- [ ] 移除所有硬编码的 API Key
- [ ] 创建环境变量配置系统
- [ ] 更新 .gitignore
- [ ] 生成并配置强 JWT Secret
- [ ] 收紧 CORS 配置

### Phase 2: 稳定性提升 (第2周)

- [ ] 添加 WebSocket 心跳机制
- [ ] 实现前端自动重连
- [ ] 添加全局异常处理
- [ ] 实现 LLM 调用重试机制

### Phase 3: 测试覆盖 (第3周)

- [ ] 编写后端单元测试 (覆盖率 > 60%)
- [ ] 编写前端组件测试
- [ ] 编写 Python 服务测试
- [ ] 设置 CI 流程

### Phase 4: 性能优化 (第4周)

- [ ] 实现缓存策略
- [ ] 优化数据库查询
- [ ] 前端资源压缩
- [ ] 音频处理优化

### Phase 5: 部署就绪 (第5-6周)

- [ ] 完成 Docker 化
- [ ] 配置生产环境数据库
- [ ] 设置监控告警
- [ ] 完成 CI/CD 流程

---

## 附录

### A. 推荐的项目目录结构

```
ai/
├── .github/
│   └── workflows/
│       └── ci.yml
├── docker-compose.yml
├── .env.example
├── .gitignore
├── README.md
│
├── ai-interview-backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/interview/
│   │   │   │   ├── config/
│   │   │   │   ├── controller/
│   │   │   │   ├── dto/           # 新增：数据传输对象
│   │   │   │   ├── entity/
│   │   │   │   ├── exception/     # 新增：自定义异常
│   │   │   │   ├── handler/
│   │   │   │   ├── repository/
│   │   │   │   ├── service/
│   │   │   │   └── util/
│   │   │   └── resources/
│   │   │       ├── application.yml
│   │   │       ├── application-dev.yml
│   │   │       ├── application-prod.yml
│   │   │       └── db/migration/  # 新增：Flyway 迁移
│   │   └── test/
│   ├── Dockerfile
│   └── pom.xml
│
├── ai-interview-frontend/
│   ├── src/
│   │   ├── api/
│   │   ├── assets/
│   │   ├── components/
│   │   │   ├── common/            # 新增：通用组件
│   │   │   ├── interview/         # 新增：面试相关组件
│   │   │   └── ...
│   │   ├── composables/           # 新增：组合式函数
│   │   ├── stores/                # 新增：Pinia stores
│   │   ├── types/                 # 新增：TypeScript 类型
│   │   ├── App.vue
│   │   └── main.ts
│   ├── __tests__/                 # 新增：测试文件
│   ├── Dockerfile
│   └── package.json
│
└── ai-interview-python/
    ├── app/
    │   ├── __init__.py
    │   ├── config.py              # 新增：配置管理
    │   ├── routes/                # 新增：路由分离
    │   └── services/              # 新增：服务层
    ├── tests/                     # 新增：测试
    ├── Dockerfile
    ├── main.py
    └── requirements.txt
```

### B. 参考资源

- [Spring Boot 官方文档](https://docs.spring.io/spring-boot/docs/current/reference/html/)
- [Vue 3 官方文档](https://vuejs.org/)
- [FastAPI 官方文档](https://fastapi.tiangolo.com/)
- [OWASP 安全最佳实践](https://owasp.org/www-project-web-security-testing-guide/)

---

> 💡 **提示**：建议按照优先级顺序逐步实施优化，每完成一个阶段后进行测试验证。

> ⚠️ **重要**：在实施安全相关的更改后，请立即轮换所有已暴露的 API Key！
