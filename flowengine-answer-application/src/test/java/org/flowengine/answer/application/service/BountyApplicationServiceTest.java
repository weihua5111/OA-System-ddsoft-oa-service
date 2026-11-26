package org.flowengine.answer.application.service;

import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.community.service.PointsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 悬赏应用服务测试（Task 9）。
 * 20261126-chenweihua：纯 Mockito 单测，mock 仓储端口与 PointsService，不触库不触容器。
 * brief 钉死：非作者设置抛 / 过期 deadline 抛；补充：已设过抛（一题一悬赏）、
 * 余额不足 IllegalStateException 包装为 ServiceException("积分不足，无法悬赏") 且不落 updateBounty、
 * 成功路径 startBounty→freezeReward→updateBounty 顺序与落库列对账。
 *
 * <p>PointsService 是具体类且字段引用 community Mapper 类型，pom 已以 test scope
 * 补 flowengine-community-application 供 Mockito 织入（与 QuestionApplicationServiceTest 同口径）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("悬赏应用服务")
class BountyApplicationServiceTest {

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private PointsService pointsService;

    private BountyApplicationService service;

    private static final Long QID = 501L;
    private static final Long AUTHOR = 9L;
    private static final Long STRANGER = 7L;
    private static final String AUTHOR_NAME = "张三";

    @BeforeEach
    void setUp() {
        service = new BountyApplicationService(questionRepository, pointsService);
    }

    // ==================== 夹具 ====================

    private static QaQuestion question(String bountyStatus) {
        QaQuestion q = new QaQuestion();
        q.setId(QID);
        q.setTitle("如何报销差旅费");
        q.setAuthorId(AUTHOR);
        q.setStatus("open");
        q.setBountyStatus(bountyStatus);
        return q;
    }

    private static LocalDateTime future() {
        return LocalDateTime.now().plusDays(7);
    }

    // ==================== 设置悬赏 ====================

    @Test
    @DisplayName("成功：startBounty→freezeReward→updateBounty，落库列对账")
    void setBountySuccess() {
        QaQuestion q = question("none");
        when(questionRepository.selectById(QID)).thenReturn(q);
        LocalDateTime deadline = future();

        service.setBounty(QID, 50, deadline, AUTHOR, AUTHOR_NAME);

        InOrder order = inOrder(pointsService, questionRepository);
        order.verify(pointsService).freezeReward(AUTHOR, QID, 50, AUTHOR_NAME);
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        order.verify(questionRepository).updateBounty(captor.capture());
        QaQuestion saved = captor.getValue();
        assertEquals(50, saved.getBountyPoints());
        assertEquals("active", saved.getBountyStatus());
        assertEquals(deadline, saved.getBountyDeadline());
    }

    @Test
    @DisplayName("非作者设置抛，不冻结不落库")
    void setBountyByStrangerThrows() {
        when(questionRepository.selectById(QID)).thenReturn(question("none"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 50, future(), STRANGER, "李四"));

        assertEquals("仅提问者可设置悬赏", ex.getMessage());
        verifyNoInteractions(pointsService);
        verify(questionRepository, never()).updateBounty(any());
    }

    @Test
    @DisplayName("过期 deadline 抛，不冻结不落库")
    void setBountyWithPastDeadlineThrows() {
        when(questionRepository.selectById(QID)).thenReturn(question("none"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 50, LocalDateTime.now().minusMinutes(1), AUTHOR, AUTHOR_NAME));

        assertEquals("悬赏截止时间必须晚于当前时间", ex.getMessage());
        verifyNoInteractions(pointsService);
        verify(questionRepository, never()).updateBounty(any());
    }

    @Test
    @DisplayName("deadline 为空抛")
    void setBountyWithNullDeadlineThrows() {
        when(questionRepository.selectById(QID)).thenReturn(question("none"));

        assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 50, null, AUTHOR, AUTHOR_NAME));

        verifyNoInteractions(pointsService);
        verify(questionRepository, never()).updateBounty(any());
    }

    @Test
    @DisplayName("已设过悬赏抛（一题一悬赏），不冻结不落库")
    void setBountyTwiceThrows() {
        when(questionRepository.selectById(QID)).thenReturn(question("active"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 50, future(), AUTHOR, AUTHOR_NAME));

        assertEquals("该问题已设置过悬赏", ex.getMessage());
        verifyNoInteractions(pointsService);
        verify(questionRepository, never()).updateBounty(any());
    }

    @Test
    @DisplayName("悬赏积分<=0 抛")
    void setBountyWithNonPositivePointsThrows() {
        when(questionRepository.selectById(QID)).thenReturn(question("none"));

        assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 0, future(), AUTHOR, AUTHOR_NAME));

        verifyNoInteractions(pointsService);
        verify(questionRepository, never()).updateBounty(any());
    }

    @Test
    @DisplayName("余额不足：IllegalStateException 包装为 ServiceException，不落 updateBounty")
    void setBountyInsufficientPointsWrapped() {
        when(questionRepository.selectById(QID)).thenReturn(question("none"));
        doThrow(new IllegalStateException("积分不足，无法悬赏 50 积分"))
                .when(pointsService).freezeReward(anyLong(), anyLong(), anyInt(), anyString());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 50, future(), AUTHOR, AUTHOR_NAME));

        assertEquals("积分不足，无法悬赏", ex.getMessage());
        verify(questionRepository, never()).updateBounty(any());
    }

    @Test
    @DisplayName("问题不存在抛")
    void setBountyQuestionNotFoundThrows() {
        when(questionRepository.selectById(QID)).thenReturn(null);

        assertThrows(ServiceException.class,
                () -> service.setBounty(QID, 50, future(), AUTHOR, AUTHOR_NAME));

        verifyNoInteractions(pointsService);
    }

    @Test
    @DisplayName("问题ID为空抛，不打库")
    void setBountyNullIdThrows() {
        assertThrows(ServiceException.class,
                () -> service.setBounty(null, 50, future(), AUTHOR, AUTHOR_NAME));

        verifyNoInteractions(questionRepository, pointsService);
    }
}
