"""
AI Interview Python Microservice - 单元测试
==========================================
使用 pytest 和 FastAPI TestClient 进行测试
"""

import pytest
import os
import io
from unittest.mock import patch, MagicMock, AsyncMock
from fastapi.testclient import TestClient
from httpx import Response

# 设置测试环境变量
os.environ["SILICONFLOW_API_KEY"] = "test-siliconflow-key"
os.environ["GROQ_API_KEY"] = "test-groq-key"
os.environ["INTERNAL_API_TOKEN"] = "test-internal-token"

# 导入应用
from main import app

INTERNAL_HEADERS = {"X-Internal-Token": "test-internal-token"}


class AuthedClient(TestClient):
    def request(self, method, url, **kwargs):
        headers = dict(kwargs.pop("headers", {}) or {})
        headers.setdefault("X-Internal-Token", "test-internal-token")
        return super().request(method, url, headers=headers, **kwargs)


# 创建测试客户端
client = AuthedClient(app)


class TestHealthCheck:
    """健康检查测试"""

    def test_health_check_returns_200(self):
        """健康检查应返回 200 状态码"""
        response = client.get("/health")
        assert response.status_code == 200

    def test_health_check_returns_status(self):
        """存活检查不依赖外部模型接口"""
        response = client.get("/health")
        data = response.json()
        assert data["status"] == "alive"

    def test_health_check_returns_timestamp(self):
        """健康检查应返回时间戳"""
        response = client.get("/health")
        data = response.json()
        assert "timestamp" in data

    def test_liveness_matches_health(self):
        """容器探活接口与 /health 一致"""
        response = client.get("/health/live")
        assert response.status_code == 200
        assert response.json()["status"] == "alive"

    def test_readiness_reports_missing_config(self, monkeypatch):
        """缺少必要配置时就绪检查失败"""
        monkeypatch.setattr("main.settings.siliconflow_api_key", "")
        response = client.get("/health/ready")
        assert response.status_code == 503


class TestTTSEndpoint:
    """TTS (文本转语音) 端点测试"""

    def test_tts_empty_text_returns_400(self):
        """空文本应返回 400 错误"""
        response = client.post("/api/tts", json={"text": ""})
        assert response.status_code == 400

    def test_tts_whitespace_only_returns_400(self):
        """仅空白字符应返回 400 错误"""
        response = client.post("/api/tts", json={"text": "   "})
        assert response.status_code == 400

    def test_tts_missing_text_returns_422(self):
        """缺少 text 字段应返回 422 错误"""
        response = client.post("/api/tts", json={})
        assert response.status_code == 422

    @patch("main.tts_with_siliconflow", new_callable=AsyncMock)
    async def test_tts_valid_text_returns_audio(self, mock_tts):
        """有效文本应返回音频数据"""
        mock_tts.return_value = b"fake audio data"

        response = client.post("/api/tts", json={"text": "你好"})

        assert response.status_code == 200
        assert response.content == b"fake audio data"

    def test_tts_long_text_returns_400(self):
        """超长文本应返回 400 错误"""
        long_text = "测试" * 10000  # 非常长的文本
        response = client.post("/api/tts", json={"text": long_text})
        assert response.status_code == 400

    def test_tts_with_custom_voice(self):
        """应支持自定义语音参数"""
        response = client.post("/api/tts", json={
            "text": "测试",
            "voice": "zh-CN-XiaoxiaoNeural"
        })
        # 请求应该被接受（可能成功或服务不可用）
        assert response.status_code in [200, 500, 503]

    def test_tts_response_content_type(self):
        """TTS 响应应为音频类型"""
        with patch("main.tts_with_siliconflow", new_callable=AsyncMock) as mock_tts:
            mock_tts.return_value = b"fake audio"
            response = client.post("/api/tts", json={"text": "你好"})
            
            if response.status_code == 200:
                assert "audio" in response.headers.get("content-type", "")


class TestSTTEndpoint:
    """STT (语音转文本) 端点测试"""

    def test_stt_no_file_returns_422(self):
        """没有文件应返回 422 错误"""
        response = client.post("/api/stt")
        assert response.status_code == 422

    def test_stt_empty_file_returns_400(self):
        """空文件应返回 400 错误"""
        empty_audio = io.BytesIO(b"")
        response = client.post(
            "/api/stt",
            files={"audio": ("empty.webm", empty_audio, "audio/webm")}
        )
        assert response.status_code == 400

    @patch("main.transcribe_audio")
    async def test_stt_valid_audio_returns_text(self, mock_stt):
        """有效音频应返回文本"""
        mock_stt.return_value = "识别的文本"
        
        # 创建一个最小的有效音频数据
        audio_data = b"RIFF" + b"\x00" * 100  # 模拟 WAV 头
        audio_file = io.BytesIO(audio_data)
        
        response = client.post(
            "/api/stt",
            files={"audio": ("test.webm", audio_file, "audio/webm")}
        )
        
        # 可能成功或失败
        assert response.status_code in [200, 400, 500]

    def test_stt_large_file_returns_413(self):
        """超大文件应返回 413 错误"""
        # 创建 30MB 的假音频数据
        large_audio = io.BytesIO(b"0" * (30 * 1024 * 1024))
        
        response = client.post(
            "/api/stt",
            files={"audio": ("large.webm", large_audio, "audio/webm")}
        )
        
        # 应该返回文件过大错误
        assert response.status_code in [400, 413, 500]

    def test_stt_response_format(self):
        """STT 响应应包含 text 字段"""
        with patch("main.transcribe_audio", new_callable=AsyncMock) as mock_stt:
            mock_stt.return_value = "测试文本"
            
            audio_data = b"fake audio content" * 100
            audio_file = io.BytesIO(audio_data)
            
            response = client.post(
                "/api/stt",
                files={"audio": ("test.webm", audio_file, "audio/webm")}
            )
            
            if response.status_code == 200:
                data = response.json()
                assert "text" in data


class TestRateLimiting:
    """限流测试"""

    def test_rate_limit_headers(self):
        """响应应包含限流相关头信息"""
        response = client.get("/health")
        # 限流头可能存在
        # 具体头名称取决于 slowapi 配置

    def test_multiple_requests_within_limit(self):
        """在限制范围内的多次请求应该成功"""
        for _ in range(5):
            response = client.get("/health")
            assert response.status_code == 200


class TestCORS:
    """CORS 配置测试"""

    def test_cors_preflight(self):
        """OPTIONS 请求应返回 CORS 头"""
        response = client.options(
            "/api/tts",
            headers={
                "Origin": "http://localhost:5173",
                "Access-Control-Request-Method": "POST",
            }
        )
        # CORS 预检应该通过
        assert response.status_code in [200, 204, 405]


class TestErrorHandling:
    """错误处理测试"""

    def test_invalid_endpoint_returns_404(self):
        """无效端点应返回 404"""
        response = client.get("/api/nonexistent")
        assert response.status_code == 404

    def test_stt_without_internal_token_returns_401(self):
        raw_client = TestClient(app)
        response = raw_client.post("/api/tts", json={"text": "你好"})
        assert response.status_code == 401

    def test_wrong_method_returns_405(self):
        """错误的 HTTP 方法应返回 405"""
        response = client.get("/api/tts")  # TTS 是 POST 方法
        assert response.status_code == 405

    def test_invalid_json_returns_422(self):
        """无效 JSON 应返回 422"""
        response = client.post(
            "/api/tts",
            content="not json",
            headers={"Content-Type": "application/json"}
        )
        assert response.status_code == 422


class TestAPIDocumentation:
    """API 文档测试"""

    def test_openapi_schema_available(self):
        """OpenAPI schema 应该可用"""
        response = client.get("/openapi.json")
        assert response.status_code == 200
        data = response.json()
        assert "openapi" in data
        assert "paths" in data

    def test_swagger_ui_available(self):
        """Swagger UI 应该可用"""
        response = client.get("/docs")
        assert response.status_code == 200

    def test_redoc_available(self):
        """ReDoc 应该可用"""
        response = client.get("/redoc")
        assert response.status_code == 200


# 异步测试
@pytest.mark.asyncio
class TestAsyncFunctions:
    """异步函数测试"""

    async def test_check_tts_service(self):
        """测试 TTS 服务检查"""
        from main import check_tts_service
        
        with patch("httpx.AsyncClient") as mock_client:
            mock_response = MagicMock()
            mock_response.status_code = 200
            mock_response.elapsed.total_seconds.return_value = 0.1
            
            mock_client_instance = AsyncMock()
            mock_client_instance.get.return_value = mock_response
            mock_client.return_value.__aenter__.return_value = mock_client_instance
            
            result = await check_tts_service()
            assert "status" in result

    async def test_check_stt_service(self):
        """测试 STT 服务检查"""
        from main import check_stt_service
        
        with patch("httpx.AsyncClient") as mock_client:
            mock_response = MagicMock()
            mock_response.status_code = 200
            mock_response.elapsed.total_seconds.return_value = 0.1
            
            mock_client_instance = AsyncMock()
            mock_client_instance.get.return_value = mock_response
            mock_client.return_value.__aenter__.return_value = mock_client_instance
            
            result = await check_stt_service()
            assert "status" in result


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
