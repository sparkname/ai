package com.interview.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM 服务 - 调用 DeepSeek/Qwen API
 * 支持自动重试机制
 */
@Slf4j
@Service
public class LLMService {

    private final WebClient webClient;
    private final String model;
    private final int maxTokens;
    private final double temperature;

    public LLMService(
            @Value("${llm.base-url}") String baseUrl,
            @Value("${llm.api-key}") String apiKey,
            @Value("${llm.model}") String model,
            @Value("${llm.max-tokens}") int maxTokens,
            @Value("${llm.temperature}") double temperature) {

        this.model = model;
        this.maxTokens = maxTokens;
        this.temperature = temperature;

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(5 * 1024 * 1024))
                .build();
    }

    /**
     * 与 LLM 对话 (带重试机制)
     * 当遇到 WebClient 异常时，自动重试最多3次
     */
    @Retryable(
            retryFor = {WebClientException.class, RuntimeException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public String chat(String systemPrompt, List<Map<String, String>> conversationHistory) {
        try {
            // 构建消息列表
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt));
            messages.addAll(conversationHistory);

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model);
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", maxTokens);
            requestBody.put("temperature", temperature);
            requestBody.put("stream", false);

            log.debug("LLM 请求: {} 条消息", messages.size());

            // 调用 API
            Map<String, Object> response = webClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            // 解析响应
            if (response != null && response.containsKey("choices")) {
                List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
                if (!choices.isEmpty()) {
                    Map<String, Object> choice = choices.get(0);
                    Map<String, String> message = (Map<String, String>) choice.get("message");
                    return message.get("content");
                }
            }

            return "抱歉，我暂时无法回应。";

        } catch (WebClientException e) {
            log.warn("LLM 调用失败，准备重试: {}", e.getMessage());
            throw e;  // 抛出异常触发重试
        } catch (Exception e) {
            log.error("LLM 调用失败", e);
            throw new RuntimeException("LLM 调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 重试耗尽后的降级处理
     */
    @Recover
    public String chatFallback(Exception e, String systemPrompt, List<Map<String, String>> conversationHistory) {
        log.error("LLM 调用失败，已重试多次仍失败: {}", e.getMessage());
        return "抱歉，AI 服务暂时不可用，请稍后再试。";
    }
}
