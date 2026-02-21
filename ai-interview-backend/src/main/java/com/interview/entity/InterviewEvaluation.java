package com.interview.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 面试评估实体
 */
@Entity
@Table(name = "interview_evaluations")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 关联面试记录 (一对一)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "record_id", unique = true, nullable = false)
    private InterviewRecord record;

    @Column(name = "overall_score")
    private Integer overallScore; // 0-100

    @Column(name = "technical_score")
    private Integer technicalScore; // 技术能力评分 0-100

    @Column(name = "communication_score")
    private Integer communicationScore; // 沟通能力评分 0-100

    @Column(name = "problem_solving_score")
    private Integer problemSolvingScore; // 问题解决能力评分 0-100

    @Column(columnDefinition = "TEXT")
    private String strengths; // 优势

    @Column(columnDefinition = "TEXT")
    private String weaknesses; // 不足

    @Column(columnDefinition = "TEXT")
    private String suggestions; // 改进建议

    @Column(name = "detailed_feedback", columnDefinition = "TEXT")
    private String detailedFeedback; // 详细评语

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 计算平均分
     */
    public int calculateOverallScore() {
        int count = 0;
        int total = 0;

        if (technicalScore != null) {
            total += technicalScore;
            count++;
        }
        if (communicationScore != null) {
            total += communicationScore;
            count++;
        }
        if (problemSolvingScore != null) {
            total += problemSolvingScore;
            count++;
        }

        return count > 0 ? total / count : 0;
    }

    /**
     * 获取评分等级
     */
    public String getScoreLevel() {
        if (overallScore == null)
            return "未评估";
        if (overallScore >= 90)
            return "优秀";
        if (overallScore >= 75)
            return "良好";
        if (overallScore >= 60)
            return "合格";
        return "待提升";
    }
}
