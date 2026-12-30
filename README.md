# AI 模拟面试官

AI 驱动的智能模拟面试系统，提供真实的全语音对话面试体验。支持多个技术方向和目标公司，面试结束后自动生成多维度 AI 评估报告。

## 架构

```
┌──────────────────────────────────────────────────────────────┐
│  浏览器  Vue 3 + TypeScript                                   │
│  录音 → WebSocket → 播放 AI 语音 / 展示评估                  │
└────────────────────┬─────────────────────────────────────────┘
                     │  WebSocket + REST
┌────────────────────▼─────────────────────────────────────────┐
│  Spring Boot 3.2  (端口 8080)                                 │
│  JWT 认证  │  WebSocket 会话  │  LLM 调用  │  JPA 持久化     │
└──────┬─────────────────────────────────┬────────────────────-┘
       │ HTTP (STT / TTS)                │ HTTP
┌──────▼──────────────┐        ┌─────────▼──────────┐
│  Python FastAPI      │        │  SiliconFlow API   │
│  端口 8000           │        │  DeepSeek-V3 LLM   │
│  SenseVoice    (STT) │        └────────────────────┘
│  CosyVoice2    (TTS) │
└──────────────────────┘
       │
┌──────▼──────────────┐
│  MySQL 8.0           │  用户 / 面试记录 / 消息 / 评估
│  端口 3306           │
└──────────────────────┘
```

## 技术栈

| 层次 | 技术 |
|------|------|
| 前端 | Vue 3 + TypeScript + Pinia + Vite |
| 后端 | Spring Boot 3.2 + Spring Security + WebSocket + JPA |
| AI 服务 | Python FastAPI + SiliconFlow SenseVoice (STT) + CosyVoice2 (TTS) |
| LLM | SiliconFlow 托管 DeepSeek-V3 |
| 数据库 | MySQL 8.0（生产）/ H2（开发） |
| 缓存 | Caffeine 本地缓存 |
| 部署 | Docker + Docker Compose |

## 功能特性

- **全语音对话** — 按住录音，VAD 静默自动发送，AI 即时语音回复
- **音频打断** — 随时打断 AI，Space 快捷键触发
- **多方向面试** — 支持 Java 后端 / 前端 / 算法 / 系统设计等 11 个方向
- **多公司模拟** — 阿里 / 腾讯 / 字节 / 百度 / 美团 / 京东 / 华为
- **AI 评估报告** — 面试结束自动生成综合评分 + 技术 / 沟通 / 解决问题三维分析 + 改进建议
- **对话历史** — 完整保存面试对话，可复盘
- **JWT 认证** — 开放注册 / 登录 / Token 刷新；生产环境必须登录后才能面试

## 目录结构

```
ai/
├── ai-interview-backend/    # Spring Boot 后端
├── ai-interview-frontend/   # Vue 3 前端
├── ai-interview-python/     # Python AI 微服务（STT / TTS）
├── docs/                    # 开发文档
│   ├── deploy.md
│   ├── optimization-guide.md
│   └── ...
└── docker-compose.yml
```

## 快速启动

### 方式一：Docker（推荐）

```bash
# 1. 复制并填写环境变量
cp .env.example .env
# 编辑 .env，填入各 API Key

# 2. 一键启动所有服务
docker compose up -d

# 3. 访问
# 前端：http://localhost
# 后端、Python 和 MySQL 默认只在 Compose 内网中访问
# 生产 HTTPS、备份和回滚见 docs/deploy.md
```

### 方式二：本地手动启动

**前提条件**：Java 17+、Node.js 20+、Python 3.11+、Maven 3.8+

**1. Python AI 服务**

```bash
cd ai-interview-python
python -m venv venv

# Windows
venv\Scripts\activate
# macOS / Linux
source venv/bin/activate

pip install -r requirements.txt
export INTERNAL_API_TOKEN="local-dev-internal-token"
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

**2. Spring Boot 后端**

```bash
# PowerShell
$env:LLM_API_KEY        = "your-siliconflow-api-key"
$env:SILICONFLOW_API_KEY = "your-siliconflow-api-key"
$env:GROQ_API_KEY        = "your-groq-api-key"
$env:JWT_SECRET          = "your-jwt-secret-min-32-chars"

# Bash
export LLM_API_KEY="your-siliconflow-api-key"
export SILICONFLOW_API_KEY="your-siliconflow-api-key"
export GROQ_API_KEY="your-groq-api-key"
export JWT_SECRET="your-jwt-secret-min-32-chars"
export INTERNAL_API_TOKEN="local-dev-internal-token"

cd ai-interview-backend
mvn spring-boot:run
```

**3. 前端**

```bash
cd ai-interview-frontend
npm install
npm run dev
# 访问 http://localhost:5173
```

## API Key 获取

| 服务 | 用途 | 获取地址 |
|------|------|----------|
| SiliconFlow | LLM (DeepSeek-V3) + STT (SenseVoice) + TTS (CosyVoice2) | https://siliconflow.cn |
| Groq | 可选 STT（默认已改为 SiliconFlow） | https://console.groq.com |

## 测试

```bash
# 后端单元测试
cd ai-interview-backend
mvn test

# 前端单元测试
cd ai-interview-frontend
npm run test:run

# Python 测试
cd ai-interview-python
pytest test_main.py -v
```

## H2 开发控制台

开发环境启动后访问：`http://localhost:8080/h2-console`

- JDBC URL: `jdbc:h2:mem:interview_db`
- Username: `sa`
- Password: （空）

## 文档

| 文档 | 说明 |
|------|------|
| [docs/deploy.md](docs/deploy.md) | 单机部署、HTTPS、备份、升级和回滚 |
| [docs/optimization-guide.md](docs/optimization-guide.md) | 早期优化建议，部分内容已过时 |
| [docs/functional-test-report.md](docs/functional-test-report.md) | 早期功能测试记录，不能当作当前验收结论 |
| [docs/phase5-completion-report.md](docs/phase5-completion-report.md) | 早期集成测试记录，不能当作当前验收结论 |
| [ai-interview-backend/README.md](ai-interview-backend/README.md) | 后端开发说明 |
| [ai-interview-python/README.md](ai-interview-python/README.md) | Python 服务说明 |

## License

本仓库目前没有 LICENSE 文件。是否开源、采用何种许可证，由仓库所有者决定。
