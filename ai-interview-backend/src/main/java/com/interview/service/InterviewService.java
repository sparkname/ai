package com.interview.service;

import com.interview.dto.RecordSummary;
import com.interview.entity.InterviewMessage;
import com.interview.entity.InterviewRecord;
import com.interview.entity.InterviewRecord.InterviewStatus;
import com.interview.entity.User;
import com.interview.repository.InterviewMessageRepository;
import com.interview.repository.InterviewRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 面试服务
 * 
 * 封装面试记录的核心 CRUD 业务逻辑，
 * 提供面试记录的创建、查询、更新、删除等操作。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewService {

    private final InterviewRecordRepository interviewRecordRepository;
    private final InterviewMessageRepository interviewMessageRepository;
    private final LLMService llmService;

    // ==================== 创建操作 ====================

    /**
     * 创建面试记录
     *
     * @param record 面试记录实体
     * @return 保存后的面试记录
     */
    @Transactional
    @CacheEvict(value = "interviewRecords", allEntries = true)
    public InterviewRecord createRecord(InterviewRecord record) {
        log.info("创建面试记录: topic={}, company={}, userId={}",
                record.getTopic(), record.getCompany(),
                record.getUser() != null ? record.getUser().getId() : null);
        InterviewRecord saved = interviewRecordRepository.save(record);
        log.info("面试记录已创建: id={}", saved.getId());
        return saved;
    }

    /**
     * 为用户创建面试记录
     *
     * @param user       用户
     * @param topic      面试主题
     * @param company    目标公司
     * @param position   目标职位
     * @param difficulty 难度等级
     * @return 保存后的面试记录
     */
    @Transactional
    @CacheEvict(value = "interviewRecords", allEntries = true)
    public InterviewRecord createRecord(User user, String topic, String company,
                                        String position, String difficulty) {
        InterviewRecord record = InterviewRecord.builder()
                .user(user)
                .topic(topic)
                .company(company)
                .position(position)
                .difficulty(difficulty != null ? difficulty : "MEDIUM")
                .status(InterviewStatus.IN_PROGRESS)
                .build();
        return createRecord(record);
    }

    // ==================== 查询操作 ====================

    /**
     * 根据 ID 获取面试记录
     *
     * @param id 面试记录 ID
     * @return 面试记录（可能为空）
     */
    @Transactional(readOnly = true)
    public Optional<InterviewRecord> getById(Long id) {
        return interviewRecordRepository.findById(id);
    }

    /**
     * 根据 ID 获取面试记录（包含消息）
     *
     * @param id 面试记录 ID
     * @return 面试记录（包含消息列表）
     */
    @Transactional(readOnly = true)
    public Optional<InterviewRecord> getByIdWithMessages(Long id) {
        return interviewRecordRepository.findByIdWithMessages(id);
    }

    /**
     * 根据 ID 获取面试记录（包含评估）
     *
     * @param id 面试记录 ID
     * @return 面试记录（包含评估信息）
     */
    @Transactional(readOnly = true)
    public Optional<InterviewRecord> getByIdWithEvaluation(Long id) {
        return interviewRecordRepository.findByIdWithEvaluation(id);
    }

    /**
     * 根据 ID 获取完整面试记录（包含消息和评估）
     *
     * @param id 面试记录 ID
     * @return 面试记录（完整信息）
     */
    @Transactional(readOnly = true)
    public Optional<InterviewRecord> getByIdFull(Long id) {
        return interviewRecordRepository.findByIdWithMessagesAndEvaluation(id);
    }

    /**
     * 根据用户 ID 获取面试记录列表
     *
     * @param userId 用户 ID
     * @return 面试记录列表（按创建时间倒序）
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "interviewRecords", key = "'user:' + #userId")
    public List<InterviewRecord> getByUserId(Long userId) {
        return interviewRecordRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    /**
     * 根据用户 ID 分页获取面试记录
     *
     * @param userId   用户 ID
     * @param pageable 分页参数
     * @return 分页面试记录
     */
    @Transactional(readOnly = true)
    public Page<InterviewRecord> getByUserId(Long userId, Pageable pageable) {
        return interviewRecordRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    /**
     * 获取用户面试记录摘要列表（轻量查询）
     *
     * @param userId 用户 ID
     * @return 记录摘要列表
     */
    @Transactional(readOnly = true)
    public List<RecordSummary> getSummariesByUserId(Long userId) {
        return interviewRecordRepository.findSummariesWithScoreByUserId(userId);
    }

    /**
     * 根据用户 ID 和状态查询面试记录
     *
     * @param userId 用户 ID
     * @param status 面试状态
     * @return 面试记录列表
     */
    @Transactional(readOnly = true)
    public List<InterviewRecord> getByUserIdAndStatus(Long userId, InterviewStatus status) {
        return interviewRecordRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, status);
    }

    /**
     * 查找用户当前进行中的面试
     *
     * @param userId 用户 ID
     * @return 进行中的面试记录
     */
    @Transactional(readOnly = true)
    public Optional<InterviewRecord> getActiveInterview(Long userId) {
        return interviewRecordRepository.findByUserIdAndStatus(userId, InterviewStatus.IN_PROGRESS);
    }

    /**
     * 根据 ID 和用户 ID 查找（确保用户只能访问自己的记录）
     *
     * @param id     记录 ID
     * @param userId 用户 ID
     * @return 面试记录
     */
    @Transactional(readOnly = true)
    public Optional<InterviewRecord> getByIdAndUserId(Long id, Long userId) {
        return interviewRecordRepository.findByIdAndUserId(id, userId);
    }

    // ==================== 更新操作 ====================

    /**
     * 保存/更新面试记录
     *
     * @param record 面试记录
     * @return 更新后的面试记录
     */
    @Transactional
    @CacheEvict(value = "interviewRecords", allEntries = true)
    public InterviewRecord save(InterviewRecord record) {
        return interviewRecordRepository.save(record);
    }

    /**
     * 更新面试状态
     *
     * @param id     面试记录 ID
     * @param status 新状态
     * @return 更新后的面试记录
     */
    @Transactional
    @CacheEvict(value = "interviewRecords", allEntries = true)
    public InterviewRecord updateStatus(Long id, InterviewStatus status) {
        InterviewRecord record = interviewRecordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("面试记录不存在: " + id));
        record.setStatus(status);
        InterviewRecord updated = interviewRecordRepository.save(record);
        log.info("面试记录状态已更新: id={}, status={}", id, status);
        return updated;
    }

    /**
     * 结束面试
     *
     * @param id 面试记录 ID
     * @return 更新后的面试记录
     */
    @Transactional
    @CacheEvict(value = "interviewRecords", allEntries = true)
    public InterviewRecord endInterview(Long id) {
        InterviewRecord record = interviewRecordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("面试记录不存在: " + id));
        record.endInterview();
        InterviewRecord updated = interviewRecordRepository.save(record);
        log.info("面试已结束: id={}, duration={}s", id, updated.getDurationSeconds());
        return updated;
    }

    /**
     * 添加面试消息
     *
     * @param recordId 面试记录 ID
     * @param role     消息角色
     * @param content  消息内容
     * @return 保存后的消息
     */
    @Transactional
    public InterviewMessage addMessage(Long recordId, InterviewMessage.MessageRole role, String content) {
        InterviewRecord record = interviewRecordRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("面试记录不存在: " + recordId));

        InterviewMessage message = InterviewMessage.builder()
                .record(record)
                .role(role)
                .content(content)
                .messageOrder((int) interviewMessageRepository.countByRecordId(recordId) + 1)
                .build();

        return interviewMessageRepository.save(message);
    }

    // ==================== 删除操作 ====================

    /**
     * 删除面试记录
     *
     * @param id 面试记录 ID
     */
    @Transactional
    @CacheEvict(value = "interviewRecords", allEntries = true)
    public void deleteById(Long id) {
        log.info("删除面试记录: id={}", id);
        interviewRecordRepository.deleteById(id);
    }

    // ==================== 统计操作 ====================

    /**
     * 统计用户面试记录数量
     *
     * @param userId 用户 ID
     * @return 记录数量
     */
    @Transactional(readOnly = true)
    public long countByUserId(Long userId) {
        return interviewRecordRepository.countByUserId(userId);
    }

    /**
     * 统计用户已完成的面试数量
     *
     * @param userId 用户 ID
     * @return 已完成数量
     */
    @Transactional(readOnly = true)
    public long countCompletedByUserId(Long userId) {
        return interviewRecordRepository.countByUserIdAndStatus(userId, InterviewStatus.COMPLETED);
    }

    /**
     * 获取用户平均面试时长
     *
     * @param userId 用户 ID
     * @return 平均时长（秒）
     */
    @Transactional(readOnly = true)
    public Double getAverageDuration(Long userId) {
        return interviewRecordRepository.getAverageDurationByUserId(userId);
    }
}
