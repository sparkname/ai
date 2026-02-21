package com.interview.repository;

import com.interview.entity.InterviewMessage;
import com.interview.entity.InterviewMessage.MessageRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 面试消息 Repository
 */
@Repository
public interface InterviewMessageRepository extends JpaRepository<InterviewMessage, Long> {

    /**
     * 根据面试记录 ID 查找所有消息（按顺序）
     */
    List<InterviewMessage> findByRecordIdOrderByMessageOrderAsc(Long recordId);

    /**
     * 根据面试记录 ID 和角色查找消息
     */
    List<InterviewMessage> findByRecordIdAndRoleOrderByMessageOrderAsc(Long recordId, MessageRole role);

    /**
     * 统计面试记录的消息数量
     */
    long countByRecordId(Long recordId);

    /**
     * 统计面试记录中用户的消息数量
     */
    long countByRecordIdAndRole(Long recordId, MessageRole role);

    /**
     * 获取面试记录的最后一条消息
     */
    @Query("SELECT m FROM InterviewMessage m WHERE m.record.id = ?1 ORDER BY m.messageOrder DESC LIMIT 1")
    InterviewMessage findLastMessageByRecordId(Long recordId);

    /**
     * 删除面试记录的所有消息
     */
    void deleteByRecordId(Long recordId);
}
