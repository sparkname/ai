package com.interview.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.entity.InterviewMessage;
import com.interview.entity.InterviewRecord;
import com.interview.entity.User;
import com.interview.exception.ApiException;
import com.interview.model.InterviewSession;
import com.interview.repository.InterviewRecordRepository;
import com.interview.repository.UserRepository;
import com.interview.service.AIService;
import com.interview.service.EvaluationService;
import com.interview.service.InterviewService;
import com.interview.service.LLMService;
import com.interview.service.RateLimitService;
import com.interview.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 处理器 - 面试房间核心逻辑
 * 
 * 职责:
 * 1. 管理面试会话（支持 JWT 认证）
 * 2. 接收用户音频，调用 STT
 * 3. 调用 LLM 生成回复
 * 4. 调用 TTS 生成语音并推送
 * 5. 处理打断机制
 * 6. 持久化面试记录和消息到数据库
 * 7. 面试结束时自动生成评估
 */
@Slf4j
@Component
public class InterviewWebSocketHandler extends AbstractWebSocketHandler {

    private final AIService aiService;
    private final LLMService llmService;
    private final ObjectMapper objectMapper;
    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final InterviewService interviewService;
    private final EvaluationService evaluationService;
    private final InterviewRecordRepository interviewRecordRepository;
    private final RateLimitService rateLimitService;

    @Value("${interview.guest-mode-enabled:false}")
    private boolean guestModeEnabled;

    @Value("${interview.daily-limit:20}")
    private int dailyInterviewLimit;

    // 会话存储: sessionId -> InterviewSession
    private final Map<String, InterviewSession> sessions = new ConcurrentHashMap<>();
    private final Map<Long, Object> userStartLocks = new ConcurrentHashMap<>();

    public InterviewWebSocketHandler(AIService aiService,
            LLMService llmService,
            ObjectMapper objectMapper,
            JwtUtil jwtUtil,
            UserRepository userRepository,
            InterviewService interviewService,
            EvaluationService evaluationService,
            InterviewRecordRepository interviewRecordRepository,
            RateLimitService rateLimitService) {
        this.aiService = aiService;
        this.llmService = llmService;
        this.objectMapper = objectMapper;
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
        this.interviewService = interviewService;
        this.evaluationService = evaluationService;
        this.interviewRecordRepository = interviewRecordRepository;
        this.rateLimitService = rateLimitService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String sessionId = session.getId();
        log.info("🎤 新面试连接建立: {}", sessionId);

        // 从 WebSocket URL 提取 Token 进行认证
        Long userId = null;
        String username = null;
        boolean authenticated = false;

        try {
            String token = extractTokenFromSession(session);
            if (token != null && jwtUtil.validateToken(token)) {
                userId = jwtUtil.extractUserId(token);
                username = jwtUtil.extractUsername(token);
                authenticated = true;
                log.info("✅ 用户认证成功: userId={}, username={}", userId, username);
            }
        } catch (Exception e) {
            log.warn("用户认证失败: {}", e.getMessage());
        }

        if (!authenticated && !guestModeEnabled) {
            sendMessage(session, Map.of(
                    "type", "error",
                    "message", "请先登录后再开始面试"));
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        // 创建面试会话
        InterviewSession interviewSession = new InterviewSession(sessionId, userId, username);
        interviewSession.setSystemPrompt(getDefaultSystemPrompt());
        sessions.put(sessionId, interviewSession);

        // 发送连接消息
        if (authenticated) {
            sendMessage(session, Map.of(
                    "type", "connected",
                    "sessionId", sessionId,
                    "authenticated", true,
                    "userId", userId,
                    "username", username,
                    "message", "面试连接已建立，欢迎 " + username));
        } else {
            sendMessage(session, Map.of(
                    "type", "connected",
                    "sessionId", sessionId,
                    "authenticated", false,
                    "message", "面试连接已建立（访客模式），面试记录将不会保存"));
        }
    }

    /**
     * 从 WebSocket 会话中提取 JWT Token
     */
    private String extractTokenFromSession(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null)
            return null;

        String query = uri.getQuery();
        if (query == null)
            return null;

        // 解析 query string: token=xxx
        for (String param : query.split("&")) {
            String[] pair = param.split("=");
            if (pair.length == 2 && "token".equals(pair[0])) {
                return URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        JsonNode json = objectMapper.readTree(payload);
        String type = json.has("type") ? json.get("type").asText() : "";

        InterviewSession interviewSession = sessions.get(session.getId());
        if (interviewSession == null) {
            log.warn("会话不存在: {}", session.getId());
            return;
        }

        switch (type) {
            case "ping":
                // 心跳响应
                sendMessage(session, Map.of(
                        "type", "pong",
                        "timestamp", System.currentTimeMillis()));
                break;
            case "start_interview":
                handleStartInterview(session, interviewSession, json);
                break;
            case "end_interview":
                handleEndInterview(session, interviewSession);
                break;
            case "stop_playing":
                handleStopPlaying(session, interviewSession);
                break;
            case "config":
                handleConfig(session, interviewSession, json);
                break;
            default:
                log.warn("未知消息类型: {}", type);
        }
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
        InterviewSession interviewSession = sessions.get(session.getId());
        if (interviewSession == null) {
            return;
        }

        if (!interviewSession.isAuthenticated() || interviewSession.getRecordId() == null) {
            if (!(guestModeEnabled && !interviewSession.isAuthenticated())) {
                sendMessage(session, Map.of(
                        "type", "error",
                        "message", "请先开始面试"));
                return;
            }
        }

        ByteBuffer audioData = message.getPayload();
        log.info("📥 收到音频数据: {} bytes", audioData.remaining());

        try {
            // 1. 调用 STT 识别
            sendMessage(session, Map.of("type", "status", "status", "recognizing"));
            String userText = aiService.speechToText(audioData.array());
            if (userText == null || userText.isBlank()) {
                sendMessage(session, Map.of(
                        "type", "error",
                        "message", "没有识别到有效语音，请重新回答"));
                interviewSession.setPlaying(false);
                return;
            }
            log.info("🗣️ 用户说: {}", userText);

            // 2. 添加到对话历史
            interviewSession.addUserMessage(userText);
            sendMessage(session, Map.of(
                    "type", "user_text",
                    "text", userText));

            // 保存用户消息到数据库
            saveMessageToDatabase(interviewSession, InterviewMessage.MessageRole.USER, userText);

            // 3. 调用 LLM 生成回复
            sendMessage(session, Map.of("type", "status", "status", "thinking"));
            interviewSession.setPlaying(true);

            String aiResponse = llmService.chat(
                    interviewSession.getSystemPrompt(),
                    interviewSession.getConversationHistory());
            log.info("🤖 AI 回复: {}", aiResponse);

            // 检查是否被打断
            if (!interviewSession.isPlaying()) {
                log.info("⏹️ 已被打断，停止处理");
                return;
            }

            // 4. 添加 AI 回复到历史
            interviewSession.addAssistantMessage(aiResponse);
            sendMessage(session, Map.of(
                    "type", "ai_text",
                    "text", aiResponse));

            // 保存 AI 消息到数据库
            saveMessageToDatabase(interviewSession, InterviewMessage.MessageRole.ASSISTANT, aiResponse);

            // 5. 调用 TTS 生成语音。合成失败时保留文字回复，并给出明确提示。
            sendMessage(session, Map.of("type", "status", "status", "speaking"));
            try {
                byte[] audioBytes = aiService.textToSpeech(aiResponse);
                if (interviewSession.isPlaying() && audioBytes != null) {
                    session.sendMessage(new BinaryMessage(audioBytes));
                    sendMessage(session, Map.of("type", "audio_end"));
                }
            } catch (Exception ttsError) {
                log.error("语音合成失败", ttsError);
                sendMessage(session, Map.of(
                        "type", "error",
                        "message", "语音合成失败，请稍后重试"));
            }

            interviewSession.setPlaying(false);
            sendMessage(session, Map.of("type", "status", "status", "idle"));

        } catch (Exception e) {
            log.error("处理音频失败", e);
            String errorMessage = e.getMessage() != null && e.getMessage().contains("语音识别")
                    ? "语音识别失败，请稍后重试"
                    : "语音处理失败，请稍后重试";
            sendMessage(session, Map.of(
                    "type", "error",
                    "message", errorMessage));
            interviewSession.setPlaying(false);
        }
    }

    private void handleStartInterview(WebSocketSession session, InterviewSession interviewSession, JsonNode json)
            throws IOException {
        String topic = json.has("topic") ? json.get("topic").asText() : "Java 后端开发";
        String company = json.has("company") ? json.get("company").asText() : "某互联网公司";
        String position = json.has("position") ? json.get("position").asText() : "软件工程师";
        String difficulty = json.has("difficulty") ? json.get("difficulty").asText() : "MEDIUM";

        if (interviewSession.getUserId() != null) {
            Object lock = userStartLocks.computeIfAbsent(interviewSession.getUserId(), ignored -> new Object());
            synchronized (lock) {
                try {
                    rateLimitService.check("interview-start:" + interviewSession.getUserId(), 10, Duration.ofHours(1),
                            "开始面试过于频繁，请稍后再试");
                    LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
                    long todayCount = interviewRecordRepository.countByUserIdAndCreatedAtGreaterThanEqual(
                            interviewSession.getUserId(), startOfDay);
                    if (todayCount >= dailyInterviewLimit) {
                        throw new ApiException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                                "今日面试次数已达上限，请明天再试");
                    }
                    if (interviewSession.isAuthenticated()) {
                        User user = userRepository.findById(interviewSession.getUserId()).orElse(null);
                        if (user == null) {
                            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
                        }
                        InterviewRecord record = interviewService.createRecord(user, topic, company, position, difficulty);
                        interviewSession.setRecordId(record.getId());
                        log.info("📝 面试记录已创建: recordId={}", record.getId());
                    }
                } catch (ApiException e) {
                    sendMessage(session, Map.of("type", "error", "message", e.getMessage()));
                    return;
                } catch (Exception e) {
                    log.error("创建面试记录失败", e);
                    sendMessage(session, Map.of("type", "error", "message", "无法开始面试，请稍后重试"));
                    return;
                }
            }
        }

        // 额度检查通过后再改会话，避免被拒绝的开始请求清掉进行中的面试
        interviewSession.setTopic(topic);
        interviewSession.setCompany(company);
        interviewSession.setPosition(position);
        interviewSession.setDifficulty(difficulty);

        String prompt = String.format("""
                你是%s的资深技术面试官。你正在对候选人进行一场关于"%s"的技术面试，目标职位是%s，难度为%s。

                面试规则：
                1. 每次只问一个问题，等待用户回答
                2. 根据用户的回答进行追问或评价
                3. 语气专业但友好
                4. 回复尽量简洁，控制在 100 字以内
                5. 如果用户回答得好，给予肯定；如果回答有误，温和指出

                请开始面试，先打个招呼，然后提出第一个问题。
                """, company, topic, position, difficulty);

        interviewSession.setSystemPrompt(prompt);
        interviewSession.clearHistory();

        log.info("🎯 开始面试: {} - {} (用户: {})", company, topic, interviewSession.getUsername());

        // 让 AI 先开口
        try {
            String greeting = llmService.chat(prompt, interviewSession.getConversationHistory());
            interviewSession.addAssistantMessage(greeting);

            sendMessage(session, Map.of(
                    "type", "ai_text",
                    "text", greeting));

            // 保存开场白到数据库
            saveMessageToDatabase(interviewSession, InterviewMessage.MessageRole.ASSISTANT, greeting);

            try {
                byte[] audioBytes = aiService.textToSpeech(greeting);
                if (audioBytes != null) {
                    session.sendMessage(new BinaryMessage(audioBytes));
                    sendMessage(session, Map.of("type", "audio_end"));
                }
            } catch (Exception ttsError) {
                log.error("开场白语音合成失败", ttsError);
                sendMessage(session, Map.of("type", "error", "message", "语音合成失败，请稍后重试"));
            }

        } catch (Exception e) {
            log.error("开始面试失败", e);
            sendMessage(session, Map.of("type", "error", "message", "开始面试失败，请稍后重试"));
        }
    }

    /**
     * 处理结束面试
     */
    private void handleEndInterview(WebSocketSession session, InterviewSession interviewSession) throws IOException {
        log.info("🏁 用户结束面试: sessionId={}, recordId={}",
                interviewSession.getSessionId(), interviewSession.getRecordId());

        Long recordId = interviewSession.getRecordId();

        // 更新数据库记录
        if (recordId != null) {
            try {
                InterviewRecord record = interviewService.endInterview(recordId);
                log.info("📝 面试记录已更新为完成: recordId={}, duration={}s",
                        record.getId(), record.getDurationSeconds());

                record.setEvaluationStatus("PENDING");
                interviewService.save(record);
                log.info("📊 触发异步评估生成: recordId={}", recordId);
                evaluationService.generateEvaluationAsync(recordId);
            } catch (Exception e) {
                log.error("更新面试记录失败", e);
            }
        }

        sendMessage(session, Map.of(
                "type", "interview_ended",
                "recordId", recordId != null ? recordId : 0,
                "duration", interviewSession.getDurationSeconds(),
                "evaluationPending", recordId != null,
                "message", "面试已结束，感谢您的参与！" + (recordId != null ? "正在生成评估报告..." : "")));
    }

    private void handleStopPlaying(WebSocketSession session, InterviewSession interviewSession) throws IOException {
        log.info("⏹️ 用户请求停止播放");
        interviewSession.setPlaying(false);
        sendMessage(session, Map.of("type", "stopped"));
    }

    private void handleConfig(WebSocketSession session, InterviewSession interviewSession, JsonNode json)
            throws IOException {
        // 处理配置更新
        if (json.has("voice")) {
            // 可以配置 TTS 声音等
        }
        sendMessage(session, Map.of("type", "config_updated"));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String sessionId = session.getId();
        InterviewSession interviewSession = sessions.remove(sessionId);

        // 如果面试未正常结束，更新记录状态
        if (interviewSession != null && interviewSession.getRecordId() != null) {
            try {
                // 仅当面试仍在进行中时才自动结束
                interviewService.getById(interviewSession.getRecordId())
                        .filter(r -> r.getStatus() == InterviewRecord.InterviewStatus.IN_PROGRESS)
                        .ifPresent(r -> {
                            InterviewRecord ended = interviewService.endInterview(r.getId());
                            ended.setEvaluationStatus("PENDING");
                            interviewService.save(ended);
                            evaluationService.generateEvaluationAsync(r.getId());
                            log.info("📝 连接关闭，面试记录已更新并开始评估: recordId={}", r.getId());
                        });
            } catch (Exception e) {
                log.error("更新面试记录失败", e);
            }
        }

        log.info("👋 面试连接关闭: {} - {}", sessionId, status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("WebSocket 传输错误: {}", session.getId(), exception);
    }

    private void sendMessage(WebSocketSession session, Map<String, Object> data) throws IOException {
        if (session.isOpen()) {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(data)));
        }
    }

    /**
     * 保存消息到数据库
     */
    private void saveMessageToDatabase(InterviewSession session, InterviewMessage.MessageRole role, String content) {
        if (session.getRecordId() == null) {
            return; // 未登录用户不保存
        }

        try {
            interviewService.addMessage(session.getRecordId(), role, content);
        } catch (Exception e) {
            log.error("保存消息失败: {}", e.getMessage());
        }
    }

    private String getDefaultSystemPrompt() {
        return """
                你是一位专业的技术面试官。你将对候选人进行技术面试。
                请用中文回复，保持专业和友好的态度。
                每次回复控制在 100 字以内。
                """;
    }
}
