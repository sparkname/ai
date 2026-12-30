"""
AI Interview Python Microservice
================================
提供 STT (语音识别) 和 TTS (语音合成) 接口

优化特性:
- 使用 pydantic-settings 进行配置管理
- 添加请求限流 (slowapi)
- 增强健康检查
- 完善日志记录
"""

import io
import os
import time
import logging
from logging.handlers import RotatingFileHandler
from typing import Optional
from datetime import datetime

from dotenv import load_dotenv

# 加载 .env 文件
load_dotenv(encoding='utf-8')

# 修补 starlette.config 以避免 Windows 上的编码问题
import starlette.config
_original_read_file = starlette.config.Config._read_file
def _patched_read_file(self, file_path):
    try:
        with open(file_path, encoding='utf-8') as input_file:
            return {
                key: value
                for key, value in (
                    line.split("=", 1)
                    for line in input_file.readlines()
                    if "=" in line and not line.startswith("#")
                )
            }
    except Exception:
        return {}
starlette.config.Config._read_file = _patched_read_file

from contextlib import asynccontextmanager
from fastapi import FastAPI, File, UploadFile, HTTPException, Request
from fastapi.responses import Response, JSONResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
import httpx

# 限流 - 在配置管理之后导入以避免编码问题
from slowapi import Limiter, _rate_limit_exceeded_handler
from slowapi.util import get_remote_address
from slowapi.errors import RateLimitExceeded

# 配置管理
from config import get_settings

# ============== 初始化配置 ==============
settings = get_settings()

# ============== 配置日志 ==============
def setup_logging():
    """配置日志系统"""
    log_format = '%(asctime)s - %(name)s - %(levelname)s - %(message)s'
    
    # 创建 handlers
    handlers = [
        RotatingFileHandler(
            settings.log_file,
            maxBytes=settings.log_max_bytes,
            backupCount=settings.log_backup_count,
            encoding='utf-8'
        ),
        logging.StreamHandler()
    ]
    
    # 配置根日志器
    logging.basicConfig(
        level=getattr(logging, settings.log_level.upper(), logging.INFO),
        format=log_format,
        handlers=handlers
    )
    
    return logging.getLogger(__name__)

logger = setup_logging()

# ============== 限流器 ==============
limiter = Limiter(key_func=get_remote_address)

# ============== FastAPI App ==============
@asynccontextmanager
async def lifespan(_app: FastAPI):
    settings.validate_required()
    logger.info("Python 服务配置校验通过")
    yield

app = FastAPI(
    title="AI Interview - Python Microservice",
    description="提供 TTS 和 STT 服务，支持 AI 面试场景",
    version="1.0.0",
    lifespan=lifespan
)

# 添加限流器到应用状态
app.state.limiter = limiter
app.add_exception_handler(RateLimitExceeded, _rate_limit_exceeded_handler)

# CORS 配置
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins_list,
    allow_credentials=True,
    allow_methods=["GET", "POST", "PUT", "DELETE", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type", "X-Requested-With", "X-Internal-Token"],
)


@app.middleware("http")
async def require_internal_token(request: Request, call_next):
    if request.method != "OPTIONS" and request.url.path.startswith("/api/"):
        expected = settings.internal_api_token
        provided = request.headers.get("X-Internal-Token", "")
        if not expected or provided != expected:
            return JSONResponse(status_code=401, content={"detail": "未授权的内部调用"})
    return await call_next(request)

# ============== 数据模型 ==============
class TTSRequest(BaseModel):
    text: str
    voice: Optional[str] = None

class STTResponse(BaseModel):
    text: str
    confidence: Optional[float] = None
    duration_ms: Optional[int] = None

class ServiceStatus(BaseModel):
    status: str
    latency_ms: Optional[float] = None
    error: Optional[str] = None

class HealthResponse(BaseModel):
    status: str
    timestamp: str
    services: dict


# ============== 健康检查辅助函数 ==============
async def check_tts_service() -> dict:
    """检查 TTS 服务状态"""
    try:
        start_time = time.time()
        async with httpx.AsyncClient(timeout=5.0) as client:
            # 测试 SiliconFlow API 连通性
            response = await client.get(
                f"{settings.siliconflow_base_url.rstrip('/')}/models",
                headers={"Authorization": f"Bearer {settings.siliconflow_api_key}"}
            )
            latency_ms = (time.time() - start_time) * 1000
            
            if response.status_code == 200:
                return {"status": "healthy", "latency_ms": round(latency_ms, 2)}
            else:
                return {"status": "degraded", "latency_ms": round(latency_ms, 2), "error": f"HTTP {response.status_code}"}
    except httpx.TimeoutException:
        return {"status": "unhealthy", "error": "Connection timeout"}
    except Exception as e:
        logger.warning(f"TTS health check failed: {e}")
        return {"status": "unhealthy", "error": str(e)}


async def check_stt_service() -> dict:
    """检查 STT 服务状态"""
    try:
        start_time = time.time()
        async with httpx.AsyncClient(timeout=5.0) as client:
            if settings.stt_provider.lower() == "groq":
                response = await client.get(
                    "https://api.groq.com/openai/v1/models",
                    headers={"Authorization": f"Bearer {settings.groq_api_key}"}
                )
            else:
                response = await client.get(
                    f"{settings.siliconflow_base_url.rstrip('/')}/models",
                    headers={"Authorization": f"Bearer {settings.siliconflow_api_key}"}
                )
            latency_ms = (time.time() - start_time) * 1000
            
            if response.status_code == 200:
                return {"status": "healthy", "latency_ms": round(latency_ms, 2)}
            else:
                return {"status": "degraded", "latency_ms": round(latency_ms, 2), "error": f"HTTP {response.status_code}"}
    except httpx.TimeoutException:
        return {"status": "unhealthy", "error": "Connection timeout"}
    except Exception as e:
        logger.warning(f"STT health check failed: {e}")
        return {"status": "unhealthy", "error": str(e)}


# ============== TTS 服务 (使用 SiliconFlow API) ==============
@app.post("/api/tts", summary="文本转语音")
@limiter.limit(settings.tts_rate_limit)
async def text_to_speech(request: Request, tts_request: TTSRequest):
    """
    将文本转换为语音音频流 (MP3)
    使用 SiliconFlow 的 FishAudio TTS 服务（国内可用）
    
    限流: 10次/分钟
    """
    start_time = time.time()
    text_preview = tts_request.text[:50] + "..." if len(tts_request.text) > 50 else tts_request.text
    logger.info(f"TTS request received: text='{text_preview}', length={len(tts_request.text)}")
    
    if not tts_request.text or len(tts_request.text.strip()) == 0:
        logger.warning("TTS request rejected: empty text")
        raise HTTPException(status_code=400, detail="Text cannot be empty")
    
    if len(tts_request.text) > settings.max_text_length:
        logger.warning(f"TTS request rejected: text too long ({len(tts_request.text)} chars)")
        raise HTTPException(status_code=400, detail=f"Text too long (max {settings.max_text_length} chars)")
    
    try:
        # 方案1: 尝试使用 SiliconFlow FishAudio TTS
        audio_data = await tts_with_siliconflow(tts_request.text)
        if audio_data:
            duration_ms = int((time.time() - start_time) * 1000)
            logger.info(f"TTS completed (SiliconFlow) in {duration_ms}ms")
            return Response(
                content=audio_data,
                media_type="audio/mpeg",
                headers={
                    "Content-Disposition": "inline; filename=speech.mp3",
                    "Cache-Control": "no-cache",
                    "X-TTS-Provider": "siliconflow",
                    "X-TTS-Duration-Ms": str(duration_ms)
                }
            )
    except Exception as e:
        logger.warning(f"SiliconFlow TTS failed: {e}")
    
    try:
        # 方案2: 尝试 edge-tts
        audio_data = await tts_with_edge(tts_request.text, tts_request.voice)
        if audio_data:
            duration_ms = int((time.time() - start_time) * 1000)
            logger.info(f"TTS completed (edge-tts) in {duration_ms}ms")
            return Response(
                content=audio_data,
                media_type="audio/mpeg",
                headers={
                    "Content-Disposition": "inline; filename=speech.mp3",
                    "Cache-Control": "no-cache",
                    "X-TTS-Provider": "edge-tts",
                    "X-TTS-Duration-Ms": str(duration_ms)
                }
            )
    except Exception as e:
        logger.warning(f"Edge TTS failed: {e}")
    
    logger.error("All TTS providers failed")
    raise HTTPException(status_code=503, detail="语音合成失败，请稍后重试")


async def tts_with_siliconflow(text: str) -> bytes:
    """使用 SiliconFlow FishAudio TTS"""
    async with httpx.AsyncClient(timeout=settings.request_timeout) as client:
        response = await client.post(
            f"{settings.siliconflow_base_url.rstrip('/')}/audio/speech",
            headers={
                "Authorization": f"Bearer {settings.siliconflow_api_key}",
                "Content-Type": "application/json"
            },
            json={
                "model": settings.tts_model,
                "input": text,
                "voice": settings.tts_default_voice,
                "response_format": "mp3"
            }
        )
        
        if response.status_code == 200:
            return response.content
        else:
            raise Exception(f"SiliconFlow TTS error: {response.status_code} - {response.text}")


async def tts_with_edge(text: str, voice: str = None) -> bytes:
    """使用 edge-tts (备用方案)"""
    import edge_tts
    voice = voice or settings.tts_voice
    communicate = edge_tts.Communicate(text, voice)
    audio_buffer = io.BytesIO()
    
    async for chunk in communicate.stream():
        if chunk["type"] == "audio":
            audio_buffer.write(chunk["data"])
    
    if audio_buffer.tell() == 0:
        raise Exception("No audio data generated")
    
    return audio_buffer.getvalue()


def create_silent_mp3() -> bytes:
    """创建一个最小的静音 MP3 文件"""
    return bytes([
        0xFF, 0xFB, 0x90, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
    ] * 20)


# ============== STT 服务 (使用 Groq Whisper) ==============
@app.post("/api/stt", response_model=STTResponse, summary="语音转文本")
@limiter.limit(settings.stt_rate_limit)
async def speech_to_text(request: Request, audio: UploadFile = File(...)):
    """
    将语音音频转换为文本
    使用 Groq Whisper API (免费、快速、准确)
    
    限流: 20次/分钟
    """
    start_time = time.time()
    logger.info(f"STT request received: filename={audio.filename}, content_type={audio.content_type}")
    
    # 读取音频数据
    audio_data = await audio.read()
    
    if len(audio_data) > settings.max_audio_size:
        logger.warning(f"STT request rejected: audio too large ({len(audio_data)} bytes)")
        raise HTTPException(status_code=400, detail="Audio file too large (max 25MB)")
    
    if len(audio_data) == 0:
        logger.warning("STT request rejected: empty audio file")
        raise HTTPException(status_code=400, detail="Audio file is empty")
    
    logger.info(f"Processing audio: size={len(audio_data)} bytes")
    
    try:
        text = await transcribe_audio(audio_data, audio.filename or "audio.webm")
        duration_ms = int((time.time() - start_time) * 1000)
        
        text_preview = f"'{text[:100]}...'" if len(text) > 100 else f"'{text}'"
        logger.info(f"STT completed in {duration_ms}ms: text={text_preview}")
        
        return STTResponse(
            text=text,
            confidence=0.95,
            duration_ms=duration_ms
        )
        
    except Exception as e:
        logger.error(f"STT failed: {e}", exc_info=True)
        raise HTTPException(status_code=500, detail="语音识别失败，请稍后重试")


async def transcribe_audio(audio_data: bytes, filename: str) -> str:
    if settings.stt_provider.lower() == "groq":
        return await transcribe_with_groq(audio_data, filename)
    return await transcribe_with_siliconflow(audio_data, filename)


async def transcribe_with_siliconflow(audio_data: bytes, filename: str) -> str:
    """使用 SiliconFlow SenseVoice 进行语音识别"""
    if not any(filename.endswith(ext) for ext in ['.webm', '.mp3', '.wav', '.ogg', '.m4a', '.mp4']):
        filename = filename + '.webm'

    async with httpx.AsyncClient(timeout=60.0) as client:
        files = {
            "file": (filename, audio_data, "audio/webm"),
        }
        data = {
            "model": settings.stt_model,
        }
        response = await client.post(
            f"{settings.siliconflow_base_url.rstrip('/')}/audio/transcriptions",
            headers={"Authorization": f"Bearer {settings.siliconflow_api_key}"},
            files=files,
            data=data
        )
        if response.status_code == 200:
            result = response.json()
            return result.get("text", "").strip()
        raise Exception(f"SiliconFlow STT error ({response.status_code})")


async def transcribe_with_groq(audio_data: bytes, filename: str) -> str:
    """使用 Groq Whisper API 进行语音识别"""
    
    # 确保文件名有正确的扩展名
    if not any(filename.endswith(ext) for ext in ['.webm', '.mp3', '.wav', '.ogg', '.m4a', '.mp4']):
        filename = filename + '.webm'
    
    async with httpx.AsyncClient(timeout=60.0) as client:
        # 构建 multipart form data
        files = {
            "file": (filename, audio_data, "audio/webm"),
        }
        data = {
            "model": "whisper-large-v3-turbo",
            "language": "zh",
            "response_format": "json"
        }
        
        response = await client.post(
            "https://api.groq.com/openai/v1/audio/transcriptions",
            headers={"Authorization": f"Bearer {settings.groq_api_key}"},
            files=files,
            data=data
        )
        
        if response.status_code == 200:
            result = response.json()
            return result.get("text", "").strip()
        else:
            error_detail = response.text
            raise Exception(f"Groq API error ({response.status_code}): {error_detail}")


# ============== 增强健康检查 ==============
@app.get("/health", response_model=HealthResponse, summary="健康检查")
async def health_check():
    """
    健康检查端点
    
    检查所有依赖服务的状态:
    - TTS: SiliconFlow API
    - STT: Groq Whisper API
    """
    import asyncio
    logger.debug("Health check requested")
    
    # 并行检查所有服务
    tts_status, stt_status = await asyncio.gather(
        check_tts_service(),
        check_stt_service()
    )
    
    services = {
        "tts": tts_status,
        "stt": stt_status,
    }
    
    # 确定整体状态
    all_healthy = all(s["status"] == "healthy" for s in services.values())
    any_unhealthy = any(s["status"] == "unhealthy" for s in services.values())
    
    if all_healthy:
        overall_status = "healthy"
    elif any_unhealthy:
        overall_status = "unhealthy"
    else:
        overall_status = "degraded"
    
    logger.info(f"Health check completed: status={overall_status}")
    
    return HealthResponse(
        status=overall_status,
        timestamp=datetime.now().isoformat(),
        services=services
    )


# ============== 简单健康检查 (用于负载均衡器) ==============
@app.get("/health/live", summary="存活检查")
async def liveness_check():
    """简单的存活检查，仅检查服务是否运行"""
    return {"status": "alive"}


@app.get("/health/ready", summary="就绪检查")
async def readiness_check():
    """就绪检查，验证配置是否完整"""
    try:
        settings.validate_required()
        return {"status": "ready"}
    except ValueError as e:
        logger.error(f"Readiness check failed: {e}")
        raise HTTPException(status_code=503, detail=str(e))


# ============== 获取可用声音列表 ==============
@app.get("/api/voices", summary="获取可用的 TTS 声音列表")
async def list_voices():
    """返回可用的 TTS 声音列表"""
    return {
        "voices": [
            {"name": "FunAudioLLM/CosyVoice2-0.5B:alex", "gender": "Male", "locale": "zh-CN", "provider": "SiliconFlow"},
            {"name": "FunAudioLLM/CosyVoice2-0.5B:anna", "gender": "Female", "locale": "zh-CN", "provider": "SiliconFlow"},
            {"name": "zh-CN-YunxiNeural", "gender": "Male", "locale": "zh-CN", "provider": "edge-tts"},
            {"name": "zh-CN-XiaoxiaoNeural", "gender": "Female", "locale": "zh-CN", "provider": "edge-tts"},
        ]
    }


# ============== 测试 STT 端点 ==============
@app.get("/api/test-stt", summary="测试 STT 服务")
async def test_stt():
    """测试 Groq API Key 是否有效"""
    try:
        async with httpx.AsyncClient(timeout=10.0) as client:
            response = await client.get(
                "https://api.groq.com/openai/v1/models",
                headers={"Authorization": f"Bearer {settings.groq_api_key}"}
            )
            if response.status_code == 200:
                return {"status": "ok", "message": "Groq API Key 有效"}
            else:
                return {"status": "error", "message": f"API 验证失败: {response.status_code}"}
    except Exception as e:
        return {"status": "error", "message": str(e)}


# ============== 启动入口 ==============
if __name__ == "__main__":
    import uvicorn
    
    # 验证配置
    try:
        settings.validate_required()
        logger.info("✅ 配置验证通过")
    except ValueError as e:
        logger.error(f"❌ 配置错误: {e}")
        print(f"❌ 配置错误: {e}")
        print("请复制 .env.example 为 .env 并填入实际的 API Key")
        exit(1)
    
    logger.info("🚀 启动 AI Interview Python 微服务...")
    logger.info(f"📝 日志文件: {settings.log_file}")
    logger.info(f"🔒 CORS Origins: {settings.cors_origins_list}")
    logger.info(f"⏱️ TTS 限流: {settings.tts_rate_limit}")
    logger.info(f"⏱️ STT 限流: {settings.stt_rate_limit}")
    
    uvicorn.run(app, host="0.0.0.0", port=8000)
