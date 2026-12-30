package com.interview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.entity.InterviewEvaluation;
import com.interview.entity.InterviewMessage;
import com.interview.entity.InterviewRecord;
import com.interview.repository.InterviewEvaluationRepository;
import com.interview.repository.InterviewRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * 面试评估服务
 * 
 * 基于面试对话生成 AI 评估反馈
 * 支持异步生成评估
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private final LLMService llmService;
    private final InterviewRecordRepository recordRepository;
    private final InterviewEvaluationRepository evaluationRepository;
    private final ObjectMapper objectMapper;

    /**
     * 评估生成 Prompt 模板
     */
    private static final String EVALUATION_PROMPT_TEMPLATE = """
            你是一位资深技术面试官。请根据以下面试对话，给出客观、专业的评估。

            面试主题：%s
            目标公司：%s
            目标职位：%s
            面试难度：%s

            对话内容：
            %s

            请以 JSON 格式返回评估结果，注意：
            1. 所有评分为 0-100 的整数
            2. 优势和不足各写 2-3 点，用换行分隔
            3. 详细评语 50-100 字

            返回格式（请只返回 JSON，不要有其他内容）：
            {
              "overallScore": 75,
              "technicalScore": 80,
              "communicationScore": 70,
              "problemSolvingScore": 75,
              "strengths": "第一个优势\\n第二个优势\\n第三个优势",
              "weaknesses": "第一个不足\\n第二个不足",
              "suggestions": "具体改进建议（2-3点）",
              "detailedFeedback": "详细评语（50-100字）"
            }
            """;

    /**
     * 异步生成面试评估
     * 适用于不需要立即返回结果的场景
     * 
     * @param recordId 面试记录 ID
     * @return CompletableFuture 包含评估结果
     */
    @Async("aiTaskExecutor")
    public CompletableFuture<InterviewEvaluation> generateEvaluationAsync(Long recordId) {
        log.info("🎯 开始异步生成面试评估: recordId={}", recordId);
        try {
            InterviewEvaluation evaluation = generateEvaluation(recordId);
            return CompletableFuture.completedFuture(evaluation);
        } catch (Exception e) {
            log.error("异步生成评估失败: recordId={}", recordId, e);
            String reason = e instanceof IllegalStateException && e.getMessage() != null && !e.getMessage().isBlank()
                    ? e.getMessage()
                    : "评估生成失败，请稍后重试";
            markEvaluationFailed(recordId, reason);
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * 生成面试评估 (同步方法)
     * 
     * @param recordId 面试记录 ID
     * @return 生成的评估结果
     */
    @Transactional(noRollbackFor = IllegalStateException.class)
    public InterviewEvaluation generateEvaluation(Long recordId) {
        log.info("🎯 开始生成面试评估: recordId={}", recordId);

        // 1. 查询面试记录
        InterviewRecord record = recordRepository.findByIdWithMessagesAndEvaluation(recordId)
                .orElseThrow(() -> new IllegalArgumentException("面试记录不存在: " + recordId));

        // 2. 检查是否已有评估
        if (evaluationRepository.existsByRecordId(recordId)) {
            log.warn("面试记录 {} 已存在评估，跳过", recordId);
            record.setEvaluationStatus("COMPLETED");
            record.setEvaluationError(null);
            record.setEvaluationStartedAt(null);
            recordRepository.save(record);
            return evaluationRepository.findByRecordId(recordId).orElse(null);
        }

        // 3. 检查消息数量
        List<InterviewMessage> messages = record.getMessages();
        if (messages == null || messages.size() < 2) {
            log.warn("面试记录 {} 对话轮次过少，无法评估", recordId);
            record.setEvaluationStatus("FAILED");
            record.setEvaluationError("对话轮次不足，至少完成一轮问答后再结束面试");
            record.setEvaluationStartedAt(null);
            recordRepository.save(record);
            throw new IllegalStateException("对话轮次不足，至少完成一轮问答后再结束面试");
        }

        record.setEvaluationStatus("PENDING");
        record.setEvaluationError(null);
        record.setEvaluationStartedAt(LocalDateTime.now());
        recordRepository.save(record);

        // 4. 构建对话历史文本
        StringBuilder conversationBuilder = new StringBuilder();
        for (InterviewMessage msg : messages) {
            String role = msg.getRole() == InterviewMessage.MessageRole.USER ? "候选人" : "面试官";
            conversationBuilder.append(role).append(": ").append(msg.getContent()).append("\n\n");
        }

        // 5. 构建评估 Prompt
        String prompt = String.format(EVALUATION_PROMPT_TEMPLATE,
                record.getTopic() != null ? record.getTopic() : "技术面试",
                record.getCompany() != null ? record.getCompany() : "互联网公司",
                record.getPosition() != null ? record.getPosition() : "软件工程师",
                record.getDifficulty() != null ? record.getDifficulty() : "MEDIUM",
                conversationBuilder.toString());

        // 6. 调用 LLM 生成评估
        log.info("📝 调用 LLM 生成评估...");
        List<Map<String, String>> emptyHistory = new ArrayList<>();
        String response = llmService.chat(prompt, emptyHistory);

        // 7. 解析 LLM 响应
        InterviewEvaluation evaluation = parseEvaluationResponse(response, record);

        // 8. 保存评估
        evaluation = evaluationRepository.save(evaluation);
        // 必须把评估挂回记录。InterviewRecord.evaluation 配置了 orphanRemoval，
        // 如果保存记录时关联仍是 null，Hibernate 会把刚写入的评估删掉。
        record.setEvaluation(evaluation);
        record.setEvaluationStatus("COMPLETED");
        record.setEvaluationError(null);
        record.setEvaluationStartedAt(null);
        recordRepository.save(record);
        evictEvaluationCache(recordId);
        log.info("✅ 面试评估已生成: evaluationId={}, overallScore={}",
                evaluation.getId(), evaluation.getOverallScore());

        return evaluation;
    }

    /**
     * 解析 LLM 返回的评估 JSON
     */
    private InterviewEvaluation parseEvaluationResponse(String response, InterviewRecord record) {
        try {
            // 尝试提取 JSON 部分（LLM 可能返回额外文本）
            String jsonStr = extractJson(response);
            JsonNode json = objectMapper.readTree(jsonStr);

            InterviewEvaluation evaluation = InterviewEvaluation.builder()
                    .record(record)
                    .overallScore(getIntValue(json, "overallScore", 70))
                    .technicalScore(getIntValue(json, "technicalScore", 70))
                    .communicationScore(getIntValue(json, "communicationScore", 70))
                    .problemSolvingScore(getIntValue(json, "problemSolvingScore", 70))
                    .strengths(getTextValue(json, "strengths", "表现稳定"))
                    .weaknesses(getTextValue(json, "weaknesses", "需要更多练习"))
                    .suggestions(getTextValue(json, "suggestions", "继续加强技术深度"))
                    .detailedFeedback(getTextValue(json, "detailedFeedback", "整体表现中规中矩，建议多加练习。"))
                    .build();

            // 如果 overallScore 未设置，计算平均分
            if (evaluation.getOverallScore() == null || evaluation.getOverallScore() == 0) {
                evaluation.setOverallScore(evaluation.calculateOverallScore());
            }

            return evaluation;

        } catch (Exception e) {
            log.error("解析评估响应失败: {}", e.getMessage());
            // 返回默认评估
            return createDefaultEvaluation(record);
        }
    }

    /**
     * 从响应中提取 JSON 字符串
     */
    private String extractJson(String response) {
        // 查找 JSON 开始和结束位置
        int start = response.indexOf('{');
        int end = response.lastIndexOf('}');
        if (start != -1 && end != -1 && end > start) {
            return response.substring(start, end + 1);
        }
        return response;
    }

    private Integer getIntValue(JsonNode json, String field, int defaultValue) {
        return json.has(field) && !json.get(field).isNull()
                ? json.get(field).asInt()
                : defaultValue;
    }

    private String getTextValue(JsonNode json, String field, String defaultValue) {
        return json.has(field) && !json.get(field).isNull()
                ? json.get(field).asText()
                : defaultValue;
    }

    /**
     * 创建默认评估（解析失败时使用）
     */
    private InterviewEvaluation createDefaultEvaluation(InterviewRecord record) {
        return InterviewEvaluation.builder()
                .record(record)
                .overallScore(65)
                .technicalScore(65)
                .communicationScore(65)
                .problemSolvingScore(65)
                .strengths("表现稳定\n回答有条理")
                .weaknesses("技术深度有待加强\n需要更多练习")
                .suggestions("建议多进行模拟面试练习，加强技术深度。")
                .detailedFeedback("本次面试整体表现中规中矩，候选人态度端正，建议在技术深度上继续加强。")
                .build();
    }

    /**
     * 获取指定面试记录的评估
     * 使用缓存提高查询性能
     */
    @Cacheable(value = "evaluations", key = "#recordId", unless = "#result == null")
    public Optional<InterviewEvaluation> getEvaluation(Long recordId) {
        log.debug("📖 从数据库获取评估: recordId={}", recordId);
        return evaluationRepository.findByRecordId(recordId);
    }

    @CacheEvict(value = "evaluations", key = "#recordId")
    public void evictEvaluationCache(Long recordId) {
        log.debug("清除评估缓存: recordId={}", recordId);
    }

    @Transactional
    public void markEvaluationFailed(Long recordId, String reason) {
        if (evaluationRepository.existsByRecordId(recordId)) {
            recordRepository.findById(recordId).ifPresent(record -> {
                record.setEvaluationStatus("COMPLETED");
                record.setEvaluationError(null);
                record.setEvaluationStartedAt(null);
                recordRepository.save(record);
            });
            evictEvaluationCache(recordId);
            return;
        }
        recordRepository.findById(recordId).ifPresent(record -> {
            if ("COMPLETED".equals(record.getEvaluationStatus())) {
                return;
            }
            record.setEvaluationStatus("FAILED");
            record.setEvaluationError(reason);
            record.setEvaluationStartedAt(null);
            recordRepository.save(record);
        });
        evictEvaluationCache(recordId);
    }

    /**
     * 手动重试时占用生成权。已有评估，或评估仍在时限内生成时返回 false。
     */
    @Transactional
    public boolean claimEvaluationGeneration(Long recordId) {
        InterviewRecord record = recordRepository.findById(recordId).orElse(null);
        if (record == null || evaluationRepository.existsByRecordId(recordId)) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        int claimed = recordRepository.claimEvaluationGeneration(recordId, now, now.minusMinutes(10));
        if (claimed == 0) {
            return false;
        }
        evictEvaluationCache(recordId);
        return true;
    }

    /**
     * 获取用户的所有评估
     */
    public List<InterviewEvaluation> getUserEvaluations(Long userId) {
        return evaluationRepository.findByUserId(userId);
    }

    /**
     * 获取用户的评估统计
     * 使用缓存减少数据库查询
     */
    @Cacheable(value = "userStats", key = "'evaluation_stats_' + #userId")
    public Map<String, Object> getUserEvaluationStats(Long userId) {
        log.debug("📊 从数据库获取用户统计: userId={}", userId);
        Double avgScore = evaluationRepository.getAverageScoreByUserId(userId);
        long count = evaluationRepository.countByUserId(userId);
        Object[] avgScores = evaluationRepository.getAverageScoresByUserId(userId);

        return Map.of(
                "totalInterviews", count,
                "averageScore", avgScore != null ? avgScore : 0,
                "averageTechnicalScore", avgScores[0] != null ? avgScores[0] : 0,
                "averageCommunicationScore", avgScores[1] != null ? avgScores[1] : 0,
                "averageProblemSolvingScore", avgScores[2] != null ? avgScores[2] : 0);
    }

    /**
     * 清除用户统计缓存
     * 当有新的评估生成时调用
     */
    @CacheEvict(value = "userStats", key = "'evaluation_stats_' + #userId")
    public void evictUserStatsCache(Long userId) {
        log.debug("🗑️ 清除用户统计缓存: userId={}", userId);
    }

    /**
     * 非阻塞异步生成评估（用于面试结束时的 WebSocket 调用）
     * 使用简单线程避免阻塞 WebSocket 处理
     */
    public void generateEvaluationInBackground(Long recordId) {
        // 使用新线程异步生成评估，避免阻塞 WebSocket
        new Thread(() -> {
            try {
                Thread.sleep(2000); // 等待 2 秒确保数据已保存
                generateEvaluation(recordId);
            } catch (Exception e) {
                log.error("异步生成评估失败: recordId={}, error={}", recordId, e.getMessage());
                String reason = e instanceof IllegalStateException && e.getMessage() != null && !e.getMessage().isBlank()
                        ? e.getMessage()
                        : "评估生成失败，请稍后重试";
                markEvaluationFailed(recordId, reason);
            }
        }).start();
    }
}
