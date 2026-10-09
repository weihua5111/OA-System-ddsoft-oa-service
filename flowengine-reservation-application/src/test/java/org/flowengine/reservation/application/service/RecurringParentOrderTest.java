package org.flowengine.reservation.application.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.api.vo.RecurringSubmitResultVO;
import org.flowengine.reservation.application.cmd.RecurringSubmitCmd;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.OrderVoAssembler;
import org.flowengine.reservation.application.support.ProviderNameSupport;
import org.flowengine.reservation.application.support.ReservationDataScopeResolver;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.gateway.CredentialGateway;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.gateway.SlotInventoryGateway;
import org.flowengine.reservation.domain.repository.DeptScopeRepository;
import org.flowengine.reservation.domain.repository.FeRsvBlacklistRepository;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.domain.repository.FeRsvWaitingRepository;
import org.flowengine.reservation.domain.service.BookingRuleValidator;
import org.flowengine.reservation.domain.service.OrderNoGenerator;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 周期预约父单测试（审计 P3-4）。
 * 20261009-chenweihua：FeRsvOrder 有 parent_order_id 列、仓储有 listByParent、
 * 列表查询里甚至写好了「把父单排除掉」的条件——整套设施都在，唯独创建父单的那一行
 * 从来没人写。结果是周期预约生成的是一堆互不相识的散单：
 * 用户无法「一次性取消整个周期」，运营也无法按周期统计。
 *
 * <p>本测试只覆盖父单创建，不涉及「读 fe_rsv_recurring_template」——
 * 后者要求 RecurringSubmitCmd 增加 templateId，而该 record 直接绑 @RequestBody，
 * 加字段即改 HTTP 契约，需另行确认。
 */
@Tag("dev")
@DisplayName("周期预约：创建父单并把子单挂上去")
class RecurringParentOrderTest {

    private static final Long SERVICE_ID = 990041L;
    private static final LocalDate START_DATE = LocalDate.of(2026, 11, 2);

    private final AtomicLong sequence = new AtomicLong(5000L);

    private FeRsvOrderRepository orderRepository;
    private MockedStatic<LoginHelper> loginHelper;
    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        loginHelper = Mockito.mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(9001L);
        loginHelper.when(LoginHelper::getDeptId).thenReturn(9101L);

        orderRepository = mock(FeRsvOrderRepository.class);
        // 模拟主键回填：父子单都要靠生成的主键建立关联
        doAnswer(inv -> {
            FeRsvOrder row = inv.getArgument(0);
            if (row.getId() == null) {
                row.setId(sequence.incrementAndGet());
            }
            return 1;
        }).when(orderRepository).insert(any());

        ServiceConfigGateway configGateway = mock(ServiceConfigGateway.class);
        when(configGateway.load(SERVICE_ID))
                .thenReturn(ServiceBookingProfile.fallback(SERVICE_ID, BizFormEnum.BOOKING));

        OrderStateMachine stateMachine = mock(OrderStateMachine.class);
        when(stateMachine.targetOf(any(), any(), any())).thenReturn(OrderStatusEnum.SUBMITTED);

        OrderTransitionSupport transitionSupport = mock(OrderTransitionSupport.class);
        when(transitionSupport.now()).thenReturn(START_DATE.atStartOfDay());
        when(transitionSupport.currentUserName()).thenReturn("测试用户");
        when(transitionSupport.parseStatus(any())).thenReturn(OrderStatusEnum.DRAFT);
        when(transitionSupport.transitTo(any(), any(), any(), any(), any()))
                .thenReturn(OrderStatusEnum.SUBMITTED);

        service = new OrderApplicationService(
                orderRepository,
                mock(FeRsvOrderTraceRepository.class),
                mock(FeRsvOrderDispatchRepository.class),
                mock(FeRsvBlacklistRepository.class),
                mock(FeRsvWaitingRepository.class),
                configGateway,
                mock(SlotInventoryGateway.class),
                mock(CredentialGateway.class),
                mock(ResourceQueryGateway.class),
                mock(OrderNotifySupport.class),
                mock(ProviderNameSupport.class),
                transitionSupport,
                stateMachine,
                new OrderNoGenerator(),
                mock(BookingRuleValidator.class),
                mock(OrderVoAssembler.class),
                mock(ReservationDataScopeResolver.class),
                mock(DeptScopeRepository.class),
                mock(FeRsvFormDefRepository.class));
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    @DisplayName("生成一个父单：不带父、不占库存、不流转")
    void createsOneParentOrder() {
        RecurringSubmitResultVO result = service.submitRecurring(cmd(3));

        assertNotNull(result.parentOrderId(), "周期预约要返回父单号，否则调用方无从按周期取消或统计");

        ArgumentCaptor<FeRsvOrder> captor = ArgumentCaptor.forClass(FeRsvOrder.class);
        Mockito.verify(orderRepository, Mockito.atLeastOnce()).insert(captor.capture());
        List<FeRsvOrder> parents = captor.getAllValues().stream()
                .filter(o -> o.getId() != null && o.getId().equals(Long.valueOf(result.parentOrderId())))
                .toList();
        assertEquals(1, parents.size(), "父单必须且只能有一张");
        assertNull(parents.get(0).getParentOrderId(), "父单自己不再有父");
        assertEquals(OrderStatusEnum.DRAFT.getCode(), parents.get(0).getStatus(),
                "父单只作分组容器，落在 draft 不参与流转");
    }

    @Test
    @DisplayName("每个子单都要挂到父单上")
    void childrenAreLinkedToParent() {
        RecurringSubmitResultVO result = service.submitRecurring(cmd(3));

        assertEquals(3, result.childOrderIds().size(), "本例三期全部成功");
        Long parentId = Long.valueOf(result.parentOrderId());

        ArgumentCaptor<FeRsvOrder> captor = ArgumentCaptor.forClass(FeRsvOrder.class);
        Mockito.verify(orderRepository, Mockito.atLeast(3)).update(captor.capture());
        List<FeRsvOrder> linked = captor.getAllValues().stream()
                .filter(o -> parentId.equals(o.getParentOrderId()))
                .toList();
        assertEquals(3, linked.size(),
                "子单不挂父单，父单就成了没人认领的孤行，按周期取消与统计都无从下手");
    }

    @Test
    @DisplayName("父单不占库存、不建时段明细")
    void parentDoesNotOccupyInventory() {
        service.submitRecurring(cmd(3));

        // 子单各插一次明细；父单不占库存，不应多出第四次
        Mockito.verify(orderRepository, Mockito.times(3)).insertSlots(any());
        Mockito.verify(orderRepository, Mockito.times(3)).insertResources(any());
    }

    private static RecurringSubmitCmd cmd(int repeatCount) {
        // skipConflict=false 走同事务分支，避免单元测试里拿不到 self 代理
        return new RecurringSubmitCmd(SERVICE_ID, null, "daily", null, null, repeatCount,
                START_DATE, null, 1, null, false);
    }
}
