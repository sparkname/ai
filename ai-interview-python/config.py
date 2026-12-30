"""
配置管理模块
============
使用 pydantic_settings 管理应用配置，支持环境变量和 .env 文件
"""

from pydantic_settings import BaseSettings
from pydantic import Field
from functools import lru_cache
from typing import List


class Settings(BaseSettings):
    """应用配置类"""
    
    # ========== TTS 配置 ==========
    tts_voice: str = Field(
        default="zh-CN-YunxiNeural",
        description="默认 TTS 声音（男声）"
    )
    tts_voice_female: str = Field(
        default="zh-CN-XiaoxiaoNeural",
        description="女声 TTS 声音"
    )
    tts_model: str = Field(
        default="FunAudioLLM/CosyVoice2-0.5B",
        description="SiliconFlow TTS 模型"
    )
    tts_default_voice: str = Field(
        default="FunAudioLLM/CosyVoice2-0.5B:alex",
        description="SiliconFlow 默认声音"
    )
    
    # ========== API Keys (从环境变量读取) ==========
    siliconflow_api_key: str = Field(
        default="",
        description="SiliconFlow API Key"
    )
    siliconflow_base_url: str = Field(
        default="https://api.siliconflow.cn/v1",
        description="SiliconFlow API 根地址"
    )
    groq_api_key: str = Field(
        default="",
        description="Groq API Key"
    )
    stt_provider: str = Field(
        default="siliconflow",
        description="语音识别供应商：siliconflow 或 groq"
    )
    stt_model: str = Field(
        default="FunAudioLLM/SenseVoiceSmall",
        description="SiliconFlow 语音识别模型"
    )
    internal_api_token: str = Field(
        default="",
        description="后端调用语音接口使用的内部凭证"
    )
    
    # ========== CORS 配置 ==========
    cors_origins: str = Field(
        default="http://localhost:5173,http://localhost:3000,http://localhost:8080",
        description="允许的 CORS 来源，逗号分隔"
    )
    
    # ========== 服务配置 ==========
    max_audio_size: int = Field(
        default=25 * 1024 * 1024,
        description="最大音频文件大小 (bytes)"
    )
    max_text_length: int = Field(
        default=5000,
        description="TTS 最大文本长度"
    )
    request_timeout: float = Field(
        default=30.0,
        description="HTTP 请求超时时间 (秒)"
    )
    
    # ========== 限流配置 ==========
    tts_rate_limit: str = Field(
        default="10/minute",
        description="TTS 接口限流"
    )
    stt_rate_limit: str = Field(
        default="20/minute",
        description="STT 接口限流"
    )
    
    # ========== 日志配置 ==========
    log_level: str = Field(
        default="INFO",
        description="日志级别"
    )
    log_file: str = Field(
        default="app.log",
        description="日志文件路径"
    )
    log_max_bytes: int = Field(
        default=10 * 1024 * 1024,
        description="日志文件最大大小 (bytes)"
    )
    log_backup_count: int = Field(
        default=5,
        description="日志备份文件数量"
    )
    
    # ========== 支持的音频类型 ==========
    allowed_audio_types: List[str] = Field(
        default=["audio/wav", "audio/webm", "audio/mp3", "audio/mpeg", "audio/ogg"],
        description="允许的音频 MIME 类型"
    )
    
    @property
    def cors_origins_list(self) -> List[str]:
        """获取 CORS 来源列表"""
        return [origin.strip() for origin in self.cors_origins.split(",") if origin.strip()]
    
    def validate_required(self) -> None:
        """验证必要的配置是否已设置"""
        missing = []
        if self.stt_provider.lower() == "groq" and not self.groq_api_key:
            missing.append("GROQ_API_KEY")
        if not self.siliconflow_api_key:
            missing.append("SILICONFLOW_API_KEY")
        if not self.internal_api_token:
            missing.append("INTERNAL_API_TOKEN")
        if missing:
            raise ValueError(f"缺少必要的环境变量: {', '.join(missing)}. 请参考 .env.example 配置")
    
    class Config:
        env_file = ".env"
        env_file_encoding = "utf-8"
        case_sensitive = False  # 环境变量名不区分大小写


@lru_cache()
def get_settings() -> Settings:
    """
    获取应用配置的单例实例
    使用 lru_cache 确保只创建一次
    """
    return Settings()
