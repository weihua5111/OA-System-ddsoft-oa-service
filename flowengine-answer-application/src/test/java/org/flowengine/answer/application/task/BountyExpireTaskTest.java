package org.flowengine.answer.application.task;

import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.service.UserService;
import org.flowengine.community.application.community.service.PointsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 悬赏到期退还任务测试（Task 9）。
 * 20261126-chenweihua：纯 Mockito 单测，直调 public expireBounties()，不触库不触调度器。
 * brief 钉死：refundIfActive 守卫=0 verify refundReward never / =1 调用一次；
 * 补充：单题 refundReward 抛异常不中断后续题（批处理隔离）、
 * 姓名循环外一次 selectListByIds（禁 N+1）、批量上限 200、空列表短路。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("悬赏到期退还任务")
class BountyExpireTaskTest {

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private PointsService pointsService;
    @Mock
    private UserService userService;

    private BountyExpireTask task;

    private static final Long QID1 = 501L;
    private static final Long QID2 = 502L;
    private static final Long AUTHOR1 = 9L;
    private static final Long AUTHOR2 = 8L;

    @BeforeEach
    void setUp() {
        task = new BountyExpireTask(questionRepository, pointsService, userService);
    }

    // ==================== 夹具 ====================

    private static QaQuestion expired(Long id, Long authorId, int points) {
        QaQuestion q = new QaQuestion();
        q.setId(id);
        q.setAuthorId(authorId);
        q.setStatus("open");
        q.setBountyStatus("active");
        q.setBountyPoints(points);
        q.setBountyDeadline(LocalDateTime.now().minusHours(1));
        return q;
    }

    private static UserDTO user(Long id, String nickName) {
        UserDTO u = new UserDTO();
        u.setUserId(id);
        u.setNickName(nickName);
        return u;
    }

    // ==================== 幂等守卫 ====================

    @Test
    @DisplayName("守卫=0（已被并发退还）：refundReward 绝不调用")
    void guardZeroNeverRefunds() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR1, "张三")));
        when(questionRepository.refundIfActive(QID1)).thenReturn(0);

        task.expireBounties();

        verify(pointsService, never()).refundReward(anyLong(), anyLong(), anyInt(), anyString());
    }

    @Test
    @DisplayName("守卫=1：refundReward 恰好调用一次，作者/题号/分值/姓名对账")
    void guardOneRefundsExactlyOnce() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR1, "张三")));
        when(questionRepository.refundIfActive(QID1)).thenReturn(1);

        task.expireBounties();

        verify(pointsService, times(1)).refundReward(AUTHOR1, QID1, 30, "张三");
    }

    @Test
    @DisplayName("混合守卫：第一题=0 第二题=1，只退第二题")
    void mixedGuardsOnlyRefundClaimed() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30), expired(QID2, AUTHOR2, 40)));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(AUTHOR1, "张三"), user(AUTHOR2, "李四")));
        when(questionRepository.refundIfActive(QID1)).thenReturn(0);
        when(questionRepository.refundIfActive(QID2)).thenReturn(1);

        task.expireBounties();

        verify(pointsService, times(1)).refundReward(anyLong(), anyLong(), anyInt(), anyString());
        verify(pointsService).refundReward(AUTHOR2, QID2, 40, "李四");
        verify(pointsService, never()).refundReward(eq(AUTHOR1), eq(QID1), anyInt(), anyString());
    }

    // ==================== 批处理隔离 ====================

    @Test
    @DisplayName("单题 refundReward 抛异常不中断：第二题仍退还，任务不向外抛")
    void singleFailureDoesNotBreakBatch() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30), expired(QID2, AUTHOR2, 40)));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(AUTHOR1, "张三"), user(AUTHOR2, "李四")));
        when(questionRepository.refundIfActive(QID1)).thenReturn(1);
        when(questionRepository.refundIfActive(QID2)).thenReturn(1);
        doThrow(new RuntimeException("db down"))
                .when(pointsService).refundReward(eq(AUTHOR1), eq(QID1), anyInt(), anyString());

        assertDoesNotThrow(() -> task.expireBounties());

        verify(pointsService, times(1)).refundReward(AUTHOR2, QID2, 40, "李四");
    }

    // ==================== 批量与短路 ====================

    @Test
    @DisplayName("姓名循环外一次批量取（禁 N+1）：两题两作者只查一次 selectListByIds")
    void namesFetchedOnceOutsideLoop() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30), expired(QID2, AUTHOR2, 40)));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(AUTHOR1, "张三"), user(AUTHOR2, "李四")));
        when(questionRepository.refundIfActive(anyLong())).thenReturn(1);

        task.expireBounties();

        ArgumentCaptor<List<Long>> captor = ArgumentCaptor.forClass(List.class);
        verify(userService, times(1)).selectListByIds(captor.capture());
        assertTrue(captor.getValue().containsAll(List.of(AUTHOR1, AUTHOR2)));
    }

    @Test
    @DisplayName("空列表短路：不打积分与用户端口")
    void emptyListShortCircuits() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of());

        task.expireBounties();

        verifyNoInteractions(pointsService, userService);
        verify(questionRepository, never()).refundIfActive(anyLong());
    }

    @Test
    @DisplayName("批量上限 200：selectExpiredBounties(now, 200)")
    void batchLimitIs200() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of());

        task.expireBounties();

        verify(questionRepository).selectExpiredBounties(any(LocalDateTime.class), eq(200));
    }

    @Test
    @DisplayName("作者姓名缺失兜底空串，仍完成退还")
    void missingNameFallsBackToEmpty() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of());
        when(questionRepository.refundIfActive(QID1)).thenReturn(1);

        task.expireBounties();

        verify(pointsService).refundReward(AUTHOR1, QID1, 30, "");
    }
}
