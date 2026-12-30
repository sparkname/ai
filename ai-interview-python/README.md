# AI 面试官 — Python 微服务

FastAPI 微服务，为 Spring Boot 后端提供 STT（语音识别）和 TTS（语音合成）HTTP 接口。

## 服务端点

| 端点 | 方法 | 说明 | 限流 |
|------|------|------|------|
| `/health`、`/health/live` | GET | 存活检查，不访问外部模型接口 | 无 |
| `/health/ready` | GET | 就绪检查，验证配置并探测外部语音接口 | 无 |
| `/api/tts` | POST | 文本转语音，返回 MP3 音频；需要 `X-Internal-Token` | 10 次/分钟 |
| `/api/stt` | POST | 语音转文本（multipart 文件上传）；需要 `X-Internal-Token` | 20 次/分钟 |

## 依赖 API

| 服务 | 用途 | 环境变量 |
|------|------|----------|
| SiliconFlow | TTS（CosyVoice2-0.5B）和默认 STT（SenseVoiceSmall） | `SILICONFLOW_API_KEY` |
| Groq | 可选 STT（Whisper large-v3-turbo） | `GROQ_API_KEY` |
| 内部调用凭证 | 保护 `/api/*` | `INTERNAL_API_TOKEN` |

## 启动

```bash
# 1. 创建虚拟环境
python -m venv venv

# Windows
venv\Scripts\activate
# macOS / Linux
source venv/bin/activate

# 2. 安装依赖
pip install -r requirements.txt

# 3. 配置环境变量
export SILICONFLOW_API_KEY="sk-..."
# 必须与后端 INTERNAL_API_TOKEN 一致。本地开发可与后端默认值相同。
export INTERNAL_API_TOKEN="local-dev-internal-token"
# 仅当 STT_PROVIDER=groq 时需要
# export GROQ_API_KEY="gsk_..."

# 4. 启动（开发）
uvicorn main:app --host 0.0.0.0 --port 8000 --reload

# 4. 启动（生产，2 workers）
uvicorn main:app --host 0.0.0.0 --port 8000 --workers 2
```

## 接口说明

### POST /api/tts

```json
// 请求体
{ "text": "你好，欢迎参加面试", "voice": "alex" }

// 响应：MP3 音频流，Content-Type: audio/mpeg
```

### POST /api/stt

```
// multipart/form-data
// 字段名：audio，支持 webm / mp3 / wav / ogg，最大 25MB

// 响应体
{ "text": "识别出的文字", "confidence": 0.95, "duration_ms": 312 }
```

## 测试

```bash
pytest test_main.py -v
```

测试覆盖：健康检查 / TTS 参数验证 / STT 文件验证 / 限流 / 边缘用例（特殊字符 / 超长文本）

## 降级策略（TTS）

1. SiliconFlow CosyVoice2（主）
2. Edge-TTS 微软语音（备）
3. 全部失败时返回 503 和中文错误，不再把静音 MP3 当成成功
