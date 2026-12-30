package com.interview.repository;

import com.interview.dto.RecordSummary;
import com.interview.entity.InterviewRecord;
import com.interview.entity.InterviewRecord.InterviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 面试记录 Repository
 */
@Repository
public interface InterviewRecordRepository extends JpaRepository<InterviewRecord, Long> {

    /**
     * 根据用户 ID 查找面试记录（分页）
     */
    Page<InterviewRecord> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    /**
     * 根据用户 ID 查找所有面试记录
     */
    List<InterviewRecord> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * 根据用户 ID 和状态查找面试记录
     */
    List<InterviewRecord> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, InterviewStatus status);

    /**
     * 查找用户正在进行的面试
     */
    Optional<InterviewRecord> findByUserIdAndStatus(Long userId, InterviewStatus status);

    /**
     * 统计用户的面试记录数量
     */
    long countByUserId(Long userId);

    /**
     * 统计用户在指定时间之后创建的面试次数
     */
    long countByUserIdAndCreatedAtGreaterThanEqual(Long userId, LocalDateTime start);

    /**
     * 统计用户已完成的面试数量
     */
    long countByUserIdAndStatus(Long userId, InterviewStatus status);

    /**
     * 查找某时间段内的面试记录
     */
    List<InterviewRecord> findByUserIdAndCreatedAtBetween(Long userId, LocalDateTime start, LocalDateTime end);

    /**
     * 获取用户最近的面试记录
     */
    @Query("SELECT r FROM InterviewRecord r WHERE r.user.id = ?1 ORDER BY r.createdAt DESC LIMIT ?2")
    List<InterviewRecord> findRecentByUserId(Long userId, int limit);

    /**
     * 计算用户的平均面试时长
     */
    @Query("SELECT AVG(r.durationSeconds) FROM InterviewRecord r WHERE r.user.id = ?1 AND r.status = 'COMPLETED'")
    Double getAverageDurationByUserId(Long userId);

    /**
     * 根据 ID 和用户 ID 查找（确保用户只能访问自己的记录）
     */
    Optional<InterviewRecord> findByIdAndUserId(Long id, Long userId);

    /**
     * 根据 ID 查找面试记录并加载关联的消息
     */
    @Query("SELECT r FROM InterviewRecord r LEFT JOIN FETCH r.messages WHERE r.id = ?1")
    Optional<InterviewRecord> findByIdWithMessages(Long id);

    /**
     * 根据 ID 查找面试记录并加载关联的评估
     */
    @Query("SELECT r FROM InterviewRecord r LEFT JOIN FETCH r.evaluation WHERE r.id = ?1")
    Optional<InterviewRecord> findByIdWithEvaluation(Long id);
    
    // ==================== 性能优化查询方法 ====================
    
    /**
     * 使用 EntityGraph 避免 N+1 问题 - 一次性加载消息和评估
     */
    @EntityGraph(attributePaths = {"messages", "evaluation", "user"})
    @Query("SELECT r FROM InterviewRecord r WHERE r.id = :id")
    Optional<InterviewRecord> findByIdWithMessagesAndEvaluation(@Param("id") Long id);
    
    /**
     * 优化的分页查询
     */
    @Query("SELECT r FROM InterviewRecord r WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    Page<InterviewRecord> findByUserIdPaged(@Param("userId") Long userId, Pageable pageable);
    
    /**
     * 投影查询 - 只返回列表展示需要的字段，大幅减少数据传输
     */
    @Query("SELECT new com.interview.dto.RecordSummary(r.id, r.topic, r.company, r.createdAt, r.status) " +
           "FROM InterviewRecord r WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    List<RecordSummary> findSummariesByUserId(@Param("userId") Long userId);
    
    /**
     * 带评分的投影查询
     */
    @Query("SELECT new com.interview.dto.RecordSummary(r.id, r.topic, r.company, r.position, r.createdAt, r.status, r.durationSeconds, e.overallScore) " +
           "FROM InterviewRecord r LEFT JOIN r.evaluation e WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    List<RecordSummary> findSummariesWithScoreByUserId(@Param("userId") Long userId);
    
    /**
     * 分页的投影查询
     */
    @Query("SELECT new com.interview.dto.RecordSummary(r.id, r.topic, r.company, r.createdAt, r.status) " +
           "FROM InterviewRecord r WHERE r.user.id = :userId ORDER BY r.createdAt DESC")
    Page<RecordSummary> findSummariesByUserIdPaged(@Param("userId") Long userId, Pageable pageable);

    /**
     * 仅在当前没有进行中的评估时占用生成权，避免并发重试启动两个任务。
     * 超过时限仍停在 PENDING 的记录可以重新占用，避免进程中断后无法重试。
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE InterviewRecord r SET r.evaluationStatus = 'PENDING', r.evaluationError = null, r.evaluationStartedAt = :startedAt " +
           "WHERE r.id = :recordId AND (r.evaluationStatus IS NULL OR r.evaluationStatus <> 'PENDING' " +
           "OR r.evaluationStartedAt IS NULL OR r.evaluationStartedAt < :staleBefore)")
    int claimEvaluationGeneration(@Param("recordId") Long recordId,
                                  @Param("startedAt") LocalDateTime startedAt,
                                  @Param("staleBefore") LocalDateTime staleBefore);
}
