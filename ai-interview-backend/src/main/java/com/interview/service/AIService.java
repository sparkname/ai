package com.interview.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

/**
 * AI 服务 - 调用 Python 微服务的 STT/TTS
 */
@Slf4j
@Service
public class AIService {

    private final WebClient webClient;

    public AIService(
            @Value("${ai-service.python-url}") String pythonUrl,
            @Value("${ai-service.internal-token:}") String internalToken) {
        this.webClient = WebClient.builder()
                .baseUrl(pythonUrl)
                .defaultHeader("X-Internal-Token", internalToken)
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
    }

    /**
     * 语音转文本 (STT)
     */
    public String speechToText(byte[] audioData) {
        try {
            MultipartBodyBuilder builder = new MultipartBodyBuilder();
            builder.part("audio", new ByteArrayResource(audioData) {
                @Override
                public String getFilename() {
                    return "audio.webm";
                }
            }).contentType(MediaType.parseMediaType("audio/webm"));

            Map<String, Object> response = webClient.post()
                    .uri("/api/stt")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData(builder.build()))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

            if (response != null && response.containsKey("text")) {
                return (String) response.get("text");
            }
            return "";

        } catch (Exception e) {
            log.error("STT 调用失败", e);
            throw new RuntimeException("语音识别失败: " + e.getMessage());
        }
    }

    /**
     * 文本转语音 (TTS)
     */
    public byte[] textToSpeech(String text) {
        try {
            return webClient.post()
                    .uri("/api/tts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("text", text))
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();

        } catch (Exception e) {
            log.error("TTS 调用失败", e);
            throw new RuntimeException("语音合成失败: " + e.getMessage());
        }
    }

    /**
     * 健康检查
     */
    public boolean healthCheck() {
        try {
            Map<String, Object> response = webClient.get()
                    .uri("/health")
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
            return response != null && "healthy".equals(response.get("status"));
        } catch (Exception e) {
            log.warn("Python 服务健康检查失败: {}", e.getMessage());
            return false;
        }
    }
}
