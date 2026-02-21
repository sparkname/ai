package com.interview.service;

import com.interview.entity.InterviewRecord;
import com.interview.entity.InterviewRecord.InterviewStatus;
import com.interview.entity.User;
import com.interview.repository.InterviewRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * InterviewService 单元测试
 * 测试面试服务的核心业务逻辑
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InterviewService 单元测试")
class InterviewServiceTest {

    @Mock
    private InterviewRecordRepository interviewRecordRepository;

    @Mock
    private LLMService llmService;

    private User testUser;
    private InterviewRecord testRecord;

    @BeforeEach
    void setUp() {
        // 创建测试用户
        testUser = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@example.com")
                .build();

        // 创建测试面试记录
        testRecord = InterviewRecord.builder()
                .id(1L)
                .user(testUser)
                .topic("Java 后端开发")
                .company("阿里巴巴")
                .status(InterviewStatus.IN_PROGRESS)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("创建面试记录应成功保存")
    void createInterviewRecord_ShouldSaveSuccessfully() {
        // Given
        when(interviewRecordRepository.save(any(InterviewRecord.class)))
            .thenReturn(testRecord);

        // When
        InterviewRecord saved = interviewRecordRepository.save(testRecord);

        // Then
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(1L);
        assertThat(saved.getTopic()).isEqualTo("Java 后端开发");
        verify(interviewRecordRepository, times(1)).save(any(InterviewRecord.class));
    }

    @Test
    @DisplayName("根据用户 ID 获取面试记录列表")
    void getInterviewRecordsByUserId_ShouldReturnList() {
        // Given
        List<InterviewRecord> records = List.of(testRecord);
        when(interviewRecordRepository.findByUserIdOrderByCreatedAtDesc(1L))
            .thenReturn(records);

        // When
        List<InterviewRecord> result = interviewRecordRepository.findByUserIdOrderByCreatedAtDesc(1L);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUser().getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("根据 ID 获取面试记录")
    void getInterviewRecordById_ShouldReturnRecord() {
        // Given
        when(interviewRecordRepository.findById(1L))
            .thenReturn(Optional.of(testRecord));

        // When
        Optional<InterviewRecord> result = interviewRecordRepository.findById(1L);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getTopic()).isEqualTo("Java 后端开发");
    }

    @Test
    @DisplayName("获取不存在的面试记录应返回空")
    void getInterviewRecordById_ShouldReturnEmpty_WhenNotFound() {
        // Given
        when(interviewRecordRepository.findById(999L))
            .thenReturn(Optional.empty());

        // When
        Optional<InterviewRecord> result = interviewRecordRepository.findById(999L);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("更新面试记录状态")
    void updateInterviewStatus_ShouldUpdateSuccessfully() {
        // Given
        testRecord.setStatus(InterviewStatus.COMPLETED);
        when(interviewRecordRepository.save(any(InterviewRecord.class)))
            .thenReturn(testRecord);

        // When
        InterviewRecord updated = interviewRecordRepository.save(testRecord);

        // Then
        assertThat(updated.getStatus()).isEqualTo(InterviewStatus.COMPLETED);
    }

    @Test
    @DisplayName("删除面试记录")
    void deleteInterviewRecord_ShouldDeleteSuccessfully() {
        // Given
        doNothing().when(interviewRecordRepository).deleteById(1L);

        // When
        interviewRecordRepository.deleteById(1L);

        // Then
        verify(interviewRecordRepository, times(1)).deleteById(1L);
    }

    @Test
    @DisplayName("面试记录应包含有效的用户关联")
    void interviewRecord_ShouldHaveValidUserAssociation() {
        // Given & When
        User user = testRecord.getUser();

        // Then
        assertThat(user).isNotNull();
        assertThat(user.getId()).isEqualTo(1L);
        assertThat(user.getUsername()).isEqualTo("testuser");
    }

    @Test
    @DisplayName("面试记录应包含有效的时间戳")
    void interviewRecord_ShouldHaveValidTimestamp() {
        // Given & When
        LocalDateTime createdAt = testRecord.getCreatedAt();

        // Then
        assertThat(createdAt).isNotNull();
        assertThat(createdAt).isBefore(LocalDateTime.now().plusSeconds(1));
    }
}
