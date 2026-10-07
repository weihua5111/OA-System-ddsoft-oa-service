package org.flowengine.reservation.application.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 状态流转的非法路径拦截测试。
 *
 * <p>20261007-chenweihua：这组用例对应手册 §2.2 验收判据第 3 条「非法流转抛异常」。
 * 判据原文写的是 {@code IllegalStateTransitionException}，但项目实际用的是
 * {@code ReservationDomainException.illegalTransition}——它返回 {@link ServiceException}，
 * 且该异常工厂的类注释已说明取舍理由（{@code ServiceException} 是 final 不可继承，
 * 接口层统一按它捕获），所以本类名不同不是缺陷。
 *
 * <p><b>为什么必须补这组用例</b>：兜底代码本来就在（OrderTransitionSupport:63），
 * 但整个预约域 19 个测试类里没有一处断言它。非法流转返回 null 后若兜底被删，
 * 表现是「点确认按钮没反应也不报错」——不抛异常、不写库、用户只能干瞪眼，
 * 属于最容易被后续改动静默改坏的一类行为。
 */
@Tag("dev")
@DisplayName("状态流转的非法路径拦截")
class OrderTransitionSupportIllegalTest {

    private static final ServiceFlowConfig ALL_ON = ServiceFlowConfig.allEnabled();

    private FeRsvOrderRepository orderRepository;
    private FeRsvOrderTraceRepository traceRepository;
    private OrderTransitionSupport support;

    @BeforeEach
    void setUp() {
        orderRepository = mock(FeRsvOrderRepository.class);
        traceRepository = mock(FeRsvOrderTraceRepository.class);
        support = new OrderTransitionSupport(new OrderStateMachine(), orderRepository, traceRepository);
        // 合法路径才会走到这里；非法路径必须在写库之前就抛出，所以永不设返回值。
        when(orderRepository.updateStatus(any(), anyString(), anyInt(), anyString(), anyInt()))
            .thenReturn(1);
    }

    private FeRsvOrder orderAt(OrderStatusEnum status) {
        return new FeRsvOrder().setId(1001L).setStatus(status.getCode())
            .setVersion(0).setCurrentStep(status.getStepNo());
    }

    @Test
    @DisplayName("草稿态执行受理：非法，必须抛异常且不碰数据库")
    void illegalTransitionOnDraftThrowsAndSkipsWrite() {
        FeRsvOrder order = orderAt(OrderStatusEnum.DRAFT);
        ServiceException ex = assertThrows(ServiceException.class, () -> support.transit(
            order, OrderStateMachine.Action.ACCEPT, ALL_ON,
            OrderActionEnum.ACCEPT, OperatorRoleEnum.DISPATCHER, "非法受理"));
        assertTrue(ex.getMessage().contains("不能执行"),
            "异常文案要能直接透出到前端 toast，实际：" + ex.getMessage());
        // 关键断言：非法流转绝不能落到 updateStatus 与轨迹表
        verify(orderRepository, never()).updateStatus(any(), anyString(), anyInt(), anyString(), anyInt());
        verify(traceRepository, never()).insertTrace(any());
    }

    @Test
    @DisplayName("已取消态执行任何业务动作：一律拒绝")
    void terminalStateRejectsEveryAction() {
        // 遍历全集而不是挑几个：终态拒绝对所有动作都成立，
        // 挑样本则「漏了某几个动作」这件事永远不会暴露。
        for (OrderStateMachine.Action action : OrderStateMachine.Action.values()) {
            FeRsvOrder order = orderAt(OrderStatusEnum.CANCELLED);
            assertThrows(ServiceException.class, () -> support.transit(
                order, action, ALL_ON, OrderActionEnum.CANCEL, OperatorRoleEnum.APPLICANT, "取消后操作"),
                "终态cancelled 不该接受动作 " + action);
        }
    }

    @Test
    @DisplayName("已完成态执行确认结果：非法")
    void completedRejectsConfirmResult() {
        FeRsvOrder order = orderAt(OrderStatusEnum.COMPLETED);
        assertThrows(ServiceException.class, () -> support.transit(
            order, OrderStateMachine.Action.CONFIRM_RESULT, ALL_ON,
            OrderActionEnum.CONFIRM_RESULT, OperatorRoleEnum.APPLICANT, "归档后再确认"));
    }

    @Test
    @DisplayName("合法流转不受影响：受理草稿之外的正确路径能走通并写轨迹")
    void legalTransitionStillWorks() {
        FeRsvOrder order = orderAt(OrderStatusEnum.SUBMITTED);
        OrderStatusEnum landed = support.transit(order, OrderStateMachine.Action.ACCEPT, ALL_ON,
            OrderActionEnum.ACCEPT, OperatorRoleEnum.DISPATCHER, "正常受理");
        assertEquals(OrderStatusEnum.ACCEPTED, landed);
        // 落库成功后内存对象同步更新，后续轨迹与通知才不会按旧状态算
        assertEquals(OrderStatusEnum.ACCEPTED.getCode(), order.getStatus());
        assertEquals(1, order.getVersion());
        verify(orderRepository).updateStatus(1001L, OrderStatusEnum.SUBMITTED.getCode(), 0,
            OrderStatusEnum.ACCEPTED.getCode(), OrderStatusEnum.ACCEPTED.getStepNo());
        verify(traceRepository).insertTrace(any());
    }

    @Test
    @DisplayName("并发冲突走另一条异常：影响行数 0 时抛并发异常而非非法流转")
    void concurrentConflictHasItsOwnException() {
        // 判据 3 的反面：合法动作但版本对不上，必须能跟「非法流转」区分开，
        // 否则前端会把并发冲突提示成「不能执行 XX」，用户以为是自己的操作问题。
        FeRsvOrder order = orderAt(OrderStatusEnum.SUBMITTED);
        when(orderRepository.updateStatus(any(), anyString(), anyInt(), anyString(), anyInt()))
            .thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> support.transit(
            order, OrderStateMachine.Action.ACCEPT, ALL_ON,
            OrderActionEnum.ACCEPT, OperatorRoleEnum.DISPATCHER, "并发冲突"));
        assertTrue(ex.getMessage().contains("其他人操作"),
            "并发冲突应有独立文案，实际：" + ex.getMessage());
    }
}
