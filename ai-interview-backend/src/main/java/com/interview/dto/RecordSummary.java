package com.interview.dto;

import com.interview.entity.InterviewRecord.InterviewStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 面试记录摘要 DTO - 用于列表展示，避免加载完整实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecordSummary {
    
    private Long id;
    private String topic;
    private String company;
    private LocalDateTime createdAt;
    private InterviewStatus status;
    
    // 可选字段
    private String position;
    private Integer durationSeconds;
    private Integer overallScore;
    
    /**
     * 基础构造函数 - 用于 JPQL 投影查询
     */
    public RecordSummary(Long id, String topic, String company, LocalDateTime createdAt, InterviewStatus status) {
        this.id = id;
        this.topic = topic;
        this.company = company;
        this.createdAt = createdAt;
        this.status = status;
    }
    
    /**
     * 带评分的构造函数
     */
    public RecordSummary(Long id, String topic, String company, LocalDateTime createdAt, 
                         InterviewStatus status, Integer overallScore) {
        this(id, topic, company, createdAt, status);
        this.overallScore = overallScore;
    }
    
    /**
     * 完整构造函数
     */
    public RecordSummary(Long id, String topic, String company, String position, 
                         LocalDateTime createdAt, InterviewStatus status, 
                         Integer durationSeconds, Integer overallScore) {
        this.id = id;
        this.topic = topic;
        this.company = company;
        this.position = position;
        this.createdAt = createdAt;
        this.status = status;
        this.durationSeconds = durationSeconds;
        this.overallScore = overallScore;
    }
}
