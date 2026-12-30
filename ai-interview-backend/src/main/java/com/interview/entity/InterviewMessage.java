package com.interview.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * 面试消息实体
 */
@Entity
@Table(name = "interview_messages")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 关联面试记录
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "record_id", nullable = false)
    private InterviewRecord record;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private MessageRole role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "message_order", nullable = false)
    private Integer messageOrder;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 消息角色枚举
     */
    public enum MessageRole {
        USER, // 用户（候选人）
        ASSISTANT, // AI 面试官
        SYSTEM // 系统消息
    }

    /**
     * 静态工厂方法 - 创建用户消息
     */
    public static InterviewMessage userMessage(String content) {
        return InterviewMessage.builder()
                .role(MessageRole.USER)
                .content(content)
                .build();
    }

    /**
     * 静态工厂方法 - 创建 AI 消息
     */
    public static InterviewMessage assistantMessage(String content) {
        return InterviewMessage.builder()
                .role(MessageRole.ASSISTANT)
                .content(content)
                .build();
    }

    /**
     * 静态工厂方法 - 创建系统消息
     */
    public static InterviewMessage systemMessage(String content) {
        return InterviewMessage.builder()
                .role(MessageRole.SYSTEM)
                .content(content)
                .build();
    }
}
