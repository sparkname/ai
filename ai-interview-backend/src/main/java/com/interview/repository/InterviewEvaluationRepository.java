package com.interview.repository;

import com.interview.entity.InterviewEvaluation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 面试评估 Repository
 */
@Repository
public interface InterviewEvaluationRepository extends JpaRepository<InterviewEvaluation, Long> {

    /**
     * 根据面试记录 ID 查找评估
     */
    Optional<InterviewEvaluation> findByRecordId(Long recordId);

    /**
     * 检查面试记录是否已有评估
     */
    boolean existsByRecordId(Long recordId);

    /**
     * 根据用户 ID 查找所有评估（通过关联的面试记录）
     */
    @Query("SELECT e FROM InterviewEvaluation e WHERE e.record.user.id = ?1 ORDER BY e.createdAt DESC")
    List<InterviewEvaluation> findByUserId(Long userId);

    /**
     * 根据用户 ID 查找评估（分页）
     */
    @Query("SELECT e FROM InterviewEvaluation e WHERE e.record.user.id = ?1 ORDER BY e.createdAt DESC")
    Page<InterviewEvaluation> findByUserId(Long userId, Pageable pageable);

    /**
     * 计算用户的平均评分
     */
    @Query("SELECT AVG(e.overallScore) FROM InterviewEvaluation e WHERE e.record.user.id = ?1")
    Double getAverageScoreByUserId(Long userId);

    /**
     * 计算用户各项评分的平均值
     */
    @Query("SELECT AVG(e.technicalScore), AVG(e.communicationScore), AVG(e.problemSolvingScore) " +
            "FROM InterviewEvaluation e WHERE e.record.user.id = ?1")
    Object[] getAverageScoresByUserId(Long userId);

    /**
     * 获取用户最高分的评估
     */
    @Query("SELECT e FROM InterviewEvaluation e WHERE e.record.user.id = ?1 ORDER BY e.overallScore DESC LIMIT 1")
    Optional<InterviewEvaluation> findTopScoreByUserId(Long userId);

    /**
     * 统计用户的评估数量
     */
    @Query("SELECT COUNT(e) FROM InterviewEvaluation e WHERE e.record.user.id = ?1")
    long countByUserId(Long userId);

    /**
     * 删除面试记录的评估
     */
    void deleteByRecordId(Long recordId);
}
