package org.flowengine.answer.application.task;

import org.flowengine.answer.application.service.BountyApplicationService;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.service.UserService;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 悬赏到期退还任务测试（Task 9）。
 * 20261126-chenweihua：纯 Mockito 单测，直调 public expireBounties()，不触库不触调度器。
 * 20261127-裁决C：认领+退还已收进 BountyApplicationService.refundOne 独立事务，
 * 本测试 mock 的是经代理注入的 BountyApplicationService（幂等守卫=0/=1 语义由
 * BountyApplicationServiceTest 对 refundOne 直测覆盖）；此处覆盖：
 * refundOne false 不计数 / true 计数、单题 refundOne 抛异常不中断后续题（批处理隔离）、
 * 姓名循环外一次 selectListByIds（禁 N+1）、批量上限 200、空列表短路。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("悬赏到期退还任务")
class BountyExpireTaskTest {

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private BountyApplicationService bountyApplicationService;
    @Mock
    private UserService userService;

    private BountyExpireTask task;

    private static final Long QID1 = 501L;
    private static final Long QID2 = 502L;
    private static final Long AUTHOR1 = 9L;
    private static final Long AUTHOR2 = 8L;

    @BeforeEach
    void setUp() {
        task = new BountyExpireTask(questionRepository, bountyApplicationService, userService);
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

    // ==================== 委托 refundOne ====================

    @Test
    @DisplayName("refundOne 返回 false（已被并发退还）：任务不抛、参数对账仍恰调一次")
    void guardFalseDelegatesOnce() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR1, "张三")));
        when(bountyApplicationService.refundOne(QID1, AUTHOR1, 30, "张三")).thenReturn(false);

        assertDoesNotThrow(() -> task.expireBounties());

        verify(bountyApplicationService, times(1)).refundOne(QID1, AUTHOR1, 30, "张三");
    }

    @Test
    @DisplayName("refundOne 返回 true：作者/题号/分值/姓名对账，恰调一次")
    void guardTrueDelegatesExactlyOnce() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR1, "张三")));
        when(bountyApplicationService.refundOne(QID1, AUTHOR1, 30, "张三")).thenReturn(true);

        task.expireBounties();

        verify(bountyApplicationService, times(1)).refundOne(QID1, AUTHOR1, 30, "张三");
    }

    @Test
    @DisplayName("混合结果：第一题 false 第二题 true，两题均委托且参数各自对账")
    void mixedResultsDelegateBoth() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30), expired(QID2, AUTHOR2, 40)));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(AUTHOR1, "张三"), user(AUTHOR2, "李四")));
        when(bountyApplicationService.refundOne(QID1, AUTHOR1, 30, "张三")).thenReturn(false);
        when(bountyApplicationService.refundOne(QID2, AUTHOR2, 40, "李四")).thenReturn(true);

        task.expireBounties();

        verify(bountyApplicationService).refundOne(QID1, AUTHOR1, 30, "张三");
        verify(bountyApplicationService).refundOne(QID2, AUTHOR2, 40, "李四");
    }

    // ==================== 批处理隔离 ====================

    @Test
    @DisplayName("裁决C：单题 refundOne 抛异常不中断——第二题仍调用，任务不向外抛")
    void singleFailureDoesNotBreakBatch() {
        // refundOne 抛出即其独立事务已回滚（认领回到 active，下轮重扫重试），
        // 任务层只 log.error 留痕继续循环，不影响其余题退还。
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30), expired(QID2, AUTHOR2, 40)));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(AUTHOR1, "张三"), user(AUTHOR2, "李四")));
        when(bountyApplicationService.refundOne(QID1, AUTHOR1, 30, "张三"))
                .thenThrow(new RuntimeException("db down"));
        when(bountyApplicationService.refundOne(QID2, AUTHOR2, 40, "李四")).thenReturn(true);

        assertDoesNotThrow(() -> task.expireBounties());

        verify(bountyApplicationService, times(1)).refundOne(QID2, AUTHOR2, 40, "李四");
    }

    // ==================== 批量与短路 ====================

    @Test
    @DisplayName("姓名循环外一次批量取（禁 N+1）：两题两作者只查一次 selectListByIds")
    void namesFetchedOnceOutsideLoop() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30), expired(QID2, AUTHOR2, 40)));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(AUTHOR1, "张三"), user(AUTHOR2, "李四")));
        when(bountyApplicationService.refundOne(anyLong(), anyLong(), anyInt(), anyString())).thenReturn(true);

        task.expireBounties();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> captor = ArgumentCaptor.forClass(List.class);
        verify(userService, times(1)).selectListByIds(captor.capture());
        assertTrue(captor.getValue().containsAll(List.of(AUTHOR1, AUTHOR2)));
    }

    @Test
    @DisplayName("空列表短路：不打悬赏服务与用户端口")
    void emptyListShortCircuits() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of());

        task.expireBounties();

        verifyNoInteractions(bountyApplicationService, userService);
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
    @DisplayName("作者姓名缺失兜底空串，仍完成委托退还")
    void missingNameFallsBackToEmpty() {
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(expired(QID1, AUTHOR1, 30)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of());
        when(bountyApplicationService.refundOne(QID1, AUTHOR1, 30, "")).thenReturn(true);

        task.expireBounties();

        verify(bountyApplicationService).refundOne(QID1, AUTHOR1, 30, "");
    }

    @Test
    @DisplayName("bountyPoints 为 null 兜底 0，仍完成委托退还")
    void nullPointsFallsBackToZero() {
        QaQuestion q = expired(QID1, AUTHOR1, 30);
        q.setBountyPoints(null);
        when(questionRepository.selectExpiredBounties(any(LocalDateTime.class), eq(200)))
                .thenReturn(List.of(q));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR1, "张三")));
        when(bountyApplicationService.refundOne(QID1, AUTHOR1, 0, "张三")).thenReturn(true);

        task.expireBounties();

        verify(bountyApplicationService).refundOne(QID1, AUTHOR1, 0, "张三");
    }
}
