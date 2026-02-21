package com.interview.model;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 面试会话模型
 * 保存面试会话的运行时状态
 */
@Data
public class InterviewSession {

    private final String sessionId;
    private String systemPrompt;
    private List<Map<String, String>> conversationHistory = new ArrayList<>();
    private volatile boolean playing = false; // 是否正在播放语音
    private long startTime;

    // 用户认证信息
    private Long userId; // 用户 ID
    private String username; // 用户名
    private boolean authenticated = false; // 是否已认证

    // 数据库关联信息
    private Long recordId; // 面试记录数据库 ID

    // 面试配置信息
    private String topic; // 面试主题
    private String company; // 目标公司
    private String position; // 目标职位
    private String difficulty = "MEDIUM"; // 难度等级

    public InterviewSession(String sessionId) {
        this.sessionId = sessionId;
        this.startTime = System.currentTimeMillis();
    }

    public InterviewSession(String sessionId, Long userId, String username) {
        this.sessionId = sessionId;
        this.startTime = System.currentTimeMillis();
        this.userId = userId;
        this.username = username;
        this.authenticated = (userId != null);
    }

    public void addUserMessage(String content) {
        conversationHistory.add(Map.of("role", "user", "content", content));
    }

    public void addAssistantMessage(String content) {
        conversationHistory.add(Map.of("role", "assistant", "content", content));
    }

    public void clearHistory() {
        conversationHistory.clear();
    }

    /**
     * 获取面试时长（秒）
     */
    public int getDurationSeconds() {
        return (int) ((System.currentTimeMillis() - startTime) / 1000);
    }
}
