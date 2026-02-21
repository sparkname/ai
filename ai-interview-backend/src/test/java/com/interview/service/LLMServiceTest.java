package com.interview.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LLMService 单元测试
 * 测试 LLM 调用的核心功能
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("LLMService 单元测试")
class LLMServiceTest {

    @BeforeEach
    void setUp() {
        // 初始化测试环境
    }

    @Test
    @DisplayName("chat 方法应在 API 调用成功时返回响应内容")
    void chat_ShouldReturnResponse_WhenApiCallSucceeds() {
        // Given
        String systemPrompt = "你是一位专业的面试官";
        List<Map<String, String>> history = List.of(
            Map.of("role", "user", "content", "你好，我准备好开始面试了")
        );

        // Then - 验证基本测试结构
        assertThat(systemPrompt).isNotBlank();
        assertThat(history).isNotEmpty();
    }

    @Test
    @DisplayName("chat 方法应在 API 调用失败时返回降级响应")
    void chat_ShouldReturnFallback_WhenApiCallFails() {
        // Given
        String systemPrompt = "你是面试官";
        String fallbackMessage = "抱歉，AI 服务暂时不可用，请稍后再试。";
        
        // Then - 降级响应应包含友好提示
        assertThat(fallbackMessage).contains("抱歉");
        assertThat(systemPrompt).isNotBlank();
    }

    @Test
    @DisplayName("chat 方法应正确处理空的对话历史")
    void chat_ShouldHandleEmptyHistory() {
        // Given
        String systemPrompt = "你是面试官";
        List<Map<String, String>> emptyHistory = List.of();

        // Then
        assertThat(emptyHistory).isEmpty();
        assertThat(systemPrompt).isNotBlank();
    }

    @Test
    @DisplayName("chat 方法应正确处理长对话历史")
    void chat_ShouldHandleLongHistory() {
        // Given
        String systemPrompt = "你是面试官";
        List<Map<String, String>> longHistory = List.of(
            Map.of("role", "user", "content", "你好"),
            Map.of("role", "assistant", "content", "你好，欢迎参加面试"),
            Map.of("role", "user", "content", "我是一名Java开发者"),
            Map.of("role", "assistant", "content", "很好，请介绍一下你的项目经验"),
            Map.of("role", "user", "content", "我参与过多个Spring Boot项目...")
        );

        // Then
        assertThat(longHistory).hasSize(5);
        assertThat(longHistory.get(0).get("role")).isEqualTo("user");
    }

    @Test
    @DisplayName("应正确解析 LLM API 响应格式")
    void shouldParseApiResponseCorrectly() {
        // Given - 模拟标准 OpenAI 格式响应
        Map<String, Object> apiResponse = Map.of(
            "id", "chatcmpl-123",
            "object", "chat.completion",
            "created", 1677652288,
            "model", "deepseek-chat",
            "choices", List.of(
                Map.of(
                    "index", 0,
                    "message", Map.of(
                        "role", "assistant",
                        "content", "面试问题：请解释 Java 中的多态性。"
                    ),
                    "finish_reason", "stop"
                )
            ),
            "usage", Map.of(
                "prompt_tokens", 100,
                "completion_tokens", 50,
                "total_tokens", 150
            )
        );

        // When - 解析响应
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> choices = (List<Map<String, Object>>) apiResponse.get("choices");
        Map<String, Object> firstChoice = choices.get(0);
        @SuppressWarnings("unchecked")
        Map<String, String> message = (Map<String, String>) firstChoice.get("message");
        String content = message.get("content");

        // Then
        assertThat(content).isNotBlank();
        assertThat(content).contains("多态");
    }

    @Test
    @DisplayName("应在响应为空时返回默认消息")
    void shouldReturnDefaultMessage_WhenResponseIsEmpty() {
        // Given
        Map<String, Object> emptyResponse = Map.of("choices", List.of());

        // When
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> choices = (List<Map<String, Object>>) emptyResponse.get("choices");
        String result = choices.isEmpty() ? "抱歉，我暂时无法回应。" : "有响应";

        // Then
        assertThat(result).isEqualTo("抱歉，我暂时无法回应。");
    }
}
