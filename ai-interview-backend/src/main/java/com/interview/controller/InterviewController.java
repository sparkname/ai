package com.interview.controller;

import com.interview.entity.InterviewMessage;
import com.interview.entity.InterviewRecord;
import com.interview.service.InterviewService;
import com.interview.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 当前用户的面试记录查询接口。
 */
@RestController
@RequestMapping("/api/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;
    private final JwtUtil jwtUtil;

    @GetMapping("/my")
    public ResponseEntity<?> myInterviews(HttpServletRequest request) {
        Long userId = extractUserId(request);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "请先登录"));
        }
        return ResponseEntity.ok(interviewService.getSummariesByUserId(userId));
    }

    @GetMapping("/{recordId}")
    public ResponseEntity<?> interviewDetail(@PathVariable Long recordId, HttpServletRequest request) {
        Long userId = extractUserId(request);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "请先登录"));
        }

        InterviewRecord record = interviewService.getByIdFull(recordId).orElse(null);
        if (record == null) {
            return ResponseEntity.notFound().build();
        }
        if (record.getUser() == null || !record.getUser().getId().equals(userId)) {
            return ResponseEntity.status(403).body(Map.of("error", "无权访问此面试记录"));
        }

        Map<String, Object> body = new HashMap<>();
        body.put("id", record.getId());
        body.put("topic", record.getTopic());
        body.put("company", record.getCompany());
        body.put("position", record.getPosition());
        body.put("difficulty", record.getDifficulty());
        body.put("status", record.getStatus());
        body.put("durationSeconds", record.getDurationSeconds());
        body.put("createdAt", record.getCreatedAt());
        body.put("endedAt", record.getEndedAt());
        body.put("evaluationStatus", record.getEvaluationStatus());
        body.put("evaluationError", record.getEvaluationError());
        body.put("messages", record.getMessages().stream().map(this::toMessageDto).toList());
        return ResponseEntity.ok(body);
    }

    private Map<String, Object> toMessageDto(InterviewMessage message) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", message.getId());
        dto.put("role", message.getRole());
        dto.put("content", message.getContent());
        dto.put("messageOrder", message.getMessageOrder());
        dto.put("createdAt", message.getCreatedAt());
        return dto;
    }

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
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }
}
