# AI 面试官 — Spring Boot 后端

Spring Boot 3.2 主控服务，负责 JWT 认证、WebSocket 面试会话、LLM 调用和数据持久化。

## 运行环境

| 前提 | 版本 |
|------|------|
| JDK | 17+ |
| Maven | 3.8+ |
| MySQL | 8.0（生产），H2 内存库（开发） |

## 启动

```bash
# 开发模式（H2 内存库，无需 MySQL）
mvn spring-boot:run

# 生产模式
export SPRING_PROFILES_ACTIVE=prod
export DB_HOST=localhost
export DB_NAME=interview_db
export DB_USERNAME=root
export DB_PASSWORD=yourpassword
export LLM_API_KEY=sk-...
export JWT_SECRET=your-jwt-secret-min-32-chars
export INTERNAL_API_TOKEN=replace-with-a-random-internal-token
mvn spring-boot:run
```

## API 端点

| 端点 | 方法 | 说明 | 是否需要认证 |
|------|------|------|-------------|
| `/api/auth/register` | POST | 用户注册 | 否 |
| `/api/auth/login` | POST | 用户登录，返回 JWT | 否 |
| `/api/auth/me` | GET | 获取当前用户信息 | 是 |
| `/api/auth/refresh` | POST | 刷新 Token | 是 |
| `/api/evaluations/{recordId}` | GET | 获取指定面试评估 | 是 |
| `/api/evaluations/my` | GET | 分页获取我的所有评估 | 是 |
| `/api/evaluations/my/stats` | GET | 评估统计（平均分等） | 是 |
| `/api/evaluations/generate/{id}` | POST | 手动触发评估生成 | 是 |
| `/api/interviews/my` | GET | 当前用户的面试历史 | 是 |
| `/api/interviews/{recordId}` | GET | 当前用户的面试详情 | 是 |
| `/ws/interview` | WS | 面试 WebSocket，携带 `?token=` | 是 |
| `/actuator/health/liveness` | GET | 存活检查，不访问外部模型接口 | 否 |
| `/actuator/health/readiness` | GET | 就绪检查，包含数据库 | 否 |

## WebSocket 消息协议

### 客户端 → 服务端（文本）

```json
{ "type": "ping" }
{ "type": "start_interview", "topic": "Java 后端", "company": "阿里巴巴", "position": "软件工程师", "difficulty": "MEDIUM" }
{ "type": "end_interview" }
{ "type": "stop_playing" }
```

客户端 → 服务端（**Binary**）：WAV 16kHz 单声道音频数据

### 服务端 → 客户端

```json
{ "type": "connected", "sessionId": "...", "authenticated": true }
{ "type": "pong" }
{ "type": "status", "status": "recognizing|thinking|speaking|idle" }
{ "type": "user_text", "text": "识别出的候选人语音" }
{ "type": "ai_text", "text": "AI 面试官回复" }
{ "type": "audio_end" }
{ "type": "interview_ended", "recordId": 1, "evaluationPending": true }
{ "type": "error", "message": "..." }
```

服务端 → 客户端（**Binary**）：MP3 TTS 音频数据

## 项目包结构

```
com.interview/
├── config/         # Security / WebSocket / JWT过滤器 / 缓存 / 异步 / 重试
├── controller/     # AuthController / EvaluationController
├── dto/            # RecordSummary（轻量查询 DTO）
├── entity/         # User / InterviewRecord / InterviewMessage / InterviewEvaluation
├── exception/      # GlobalExceptionHandler
├── handler/        # InterviewWebSocketHandler
├── model/          # InterviewSession（WebSocket 运行时状态）
├── repository/     # 4 个 JPA Repository
├── service/        # UserService / InterviewService / LLMService / AIService / EvaluationService
└── util/           # JwtUtil
```

## H2 控制台（开发）

访问 `http://localhost:8080/h2-console`

- JDBC URL: `jdbc:h2:mem:interview_db`
- Username: `sa`
- Password: （空）

## 测试

```bash
mvn test
```
