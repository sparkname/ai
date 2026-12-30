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
import java.util.ArrayList;
import java.util.List;

/**
 * 面试记录实体
 */
@Entity
@Table(name = "interview_records")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 关联用户
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(length = 100)
    private String topic;

    @Column(length = 100)
    private String company;

    @Column(length = 100)
    private String position;

    @Column(length = 20)
    @Builder.Default
    private String difficulty = "MEDIUM"; // EASY, MEDIUM, HARD

    @Column(name = "duration_seconds")
    @Builder.Default
    private Integer durationSeconds = 0;

    @Column(length = 20)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Builder.Default
    private InterviewStatus status = InterviewStatus.IN_PROGRESS;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "evaluation_status", length = 20)
    private String evaluationStatus;

    @Column(name = "evaluation_error", length = 500)
    private String evaluationError;

    @Column(name = "evaluation_started_at")
    private LocalDateTime evaluationStartedAt;

    // 面试消息
    @OneToMany(mappedBy = "record", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("messageOrder ASC")
    @Builder.Default
    private List<InterviewMessage> messages = new ArrayList<>();

    // 面试评估
    @OneToOne(mappedBy = "record", cascade = CascadeType.ALL, orphanRemoval = true)
    private InterviewEvaluation evaluation;

    /**
     * 添加消息
     */
    public void addMessage(InterviewMessage message) {
        messages.add(message);
        message.setRecord(this);
        message.setMessageOrder(messages.size());
    }

    /**
     * 结束面试
     */
    public void endInterview() {
        this.status = InterviewStatus.COMPLETED;
        this.endedAt = LocalDateTime.now();
        if (this.createdAt != null) {
            long seconds = java.time.Duration.between(createdAt, endedAt).getSeconds();
            this.durationSeconds = (int) Math.max(0, seconds);
        }
    }

    /**
     * 面试状态枚举
     */
    public enum InterviewStatus {
        IN_PROGRESS, // 进行中
        COMPLETED, // 已完成
        CANCELLED // 已取消
    }
}
