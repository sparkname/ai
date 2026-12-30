package com.interview.controller;

import com.interview.entity.InterviewEvaluation;
import com.interview.entity.InterviewRecord;
import com.interview.service.EvaluationService;
import com.interview.service.InterviewService;
import com.interview.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 面试评估 API 控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/evaluations")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;
    private final InterviewService interviewService;
    private final JwtUtil jwtUtil;

    /**
     * 获取指定面试记录的评估
     */
    @GetMapping("/{recordId}")
    public ResponseEntity<?> getEvaluation(@PathVariable Long recordId, HttpServletRequest request) {
        log.info("📊 获取面试评估: recordId={}", recordId);

        // 验证用户身份
        Long userId = extractUserId(request);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "请先登录"));
        }

        // 验证记录归属
        InterviewRecord record = interviewService.getById(recordId).orElse(null);
        if (record == null) {
            return ResponseEntity.notFound().build();
        }
        if (!record.getUser().getId().equals(userId)) {
            return ResponseEntity.status(403).body(Map.of("error", "无权访问此面试记录"));
        }

        var evaluation = evaluationService.getEvaluation(recordId);
        if (evaluation.isPresent()) {
            return ResponseEntity.ok(toEvaluationDto(evaluation.get()));
        }
        if ("FAILED".equals(record.getEvaluationStatus())) {
            return ResponseEntity.status(409).body(Map.of(
                    "status", "failed",
                    "error", record.getEvaluationError() != null
                            ? record.getEvaluationError()
                            : "评估生成失败，请稍后重试"));
        }
        if (record.getStatus() == InterviewRecord.InterviewStatus.COMPLETED
                || "PENDING".equals(record.getEvaluationStatus())) {
            return ResponseEntity.status(202).body(Map.of(
                    "status", "pending",
                    "message", "评估生成中"));
        }
        return ResponseEntity.status(404).body(Map.of(
                "status", "missing",
                "error", "评估尚未生成"));
    }

    /**
     * 获取当前用户的所有评估
     */
    @GetMapping("/my")
    public ResponseEntity<?> getMyEvaluations(HttpServletRequest request) {
        Long userId = extractUserId(request);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "请先登录"));
        }

        List<InterviewEvaluation> evaluations = evaluationService.getUserEvaluations(userId);
        List<Map<String, Object>> dtoList = evaluations.stream()
                .map(this::toEvaluationDto)
                .collect(Collectors.toList());

        log.info("📊 获取用户评估列表: userId={}, count={}", userId, dtoList.size());
        return ResponseEntity.ok(dtoList);
    }

    /**
     * 获取当前用户的评估统计
     */
    @GetMapping("/my/stats")
    public ResponseEntity<?> getMyEvaluationStats(HttpServletRequest request) {
        Long userId = extractUserId(request);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "请先登录"));
        }

        Map<String, Object> stats = evaluationService.getUserEvaluationStats(userId);
        log.info("📊 获取用户评估统计: userId={}", userId);
        return ResponseEntity.ok(stats);
    }

    /**
     * 手动触发评估生成
     */
    @PostMapping("/generate/{recordId}")
    public ResponseEntity<?> generateEvaluation(@PathVariable Long recordId, HttpServletRequest request) {
        log.info("🎯 手动触发评估生成: recordId={}", recordId);

        // 验证用户身份
        Long userId = extractUserId(request);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "请先登录"));
        }

        // 验证记录归属
        InterviewRecord record = interviewService.getById(recordId).orElse(null);
        if (record == null) {
            return ResponseEntity.notFound().build();
        }
        if (!record.getUser().getId().equals(userId)) {
            return ResponseEntity.status(403).body(Map.of("error", "无权访问此面试记录"));
        }

        // 检查面试状态
        if (record.getStatus() != InterviewRecord.InterviewStatus.COMPLETED) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "面试尚未结束，无法生成评估"));
        }

        var existing = evaluationService.getEvaluation(recordId);
        if (existing.isPresent()) {
            return ResponseEntity.ok(toEvaluationDto(existing.get()));
        }
        if (!evaluationService.claimEvaluationGeneration(recordId)) {
            return ResponseEntity.status(202).body(Map.of(
                    "status", "pending",
                    "message", "评估生成中"));
        }
        evaluationService.generateEvaluationAsync(recordId);
        return ResponseEntity.status(202).body(Map.of(
                "status", "pending",
                "message", "评估生成中"));
    }

    /**
     * 从请求头提取用户 ID
     */
    private Long extractUserId(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authHeader.substring(7);
        try {
            if (jwtUtil.validateToken(token)) {
                return jwtUtil.extractUserId(token);
            }
        } catch (Exception e) {
            log.warn("Token 解析失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 将评估实体转换为 DTO
     */
    private Map<String, Object> toEvaluationDto(InterviewEvaluation eval) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", eval.getId());
        dto.put("recordId", eval.getRecord().getId());
        dto.put("overallScore", eval.getOverallScore());
        dto.put("technicalScore", eval.getTechnicalScore());
        dto.put("communicationScore", eval.getCommunicationScore());
        dto.put("problemSolvingScore", eval.getProblemSolvingScore());
        dto.put("strengths", eval.getStrengths());
        dto.put("weaknesses", eval.getWeaknesses());
        dto.put("suggestions", eval.getSuggestions());
        dto.put("detailedFeedback", eval.getDetailedFeedback());
        dto.put("scoreLevel", eval.getScoreLevel());
        dto.put("createdAt", eval.getCreatedAt());

        // 添加面试记录信息
        InterviewRecord record = eval.getRecord();
        dto.put("topic", record.getTopic());
        dto.put("company", record.getCompany());
        dto.put("position", record.getPosition());
        dto.put("difficulty", record.getDifficulty());
        dto.put("durationSeconds", record.getDurationSeconds());
        dto.put("interviewDate", record.getCreatedAt());

        return dto;
    }
}
