package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.application.cmd.OrderSubmitCmd;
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
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 下单时指定受约资源必须校验可约性（审计 P3-2）。
 * 20261009-chenweihua：{@code ResourceQueryGateway#isAvailable} 这个方法一直存在，
 * 派单路径（DispatchApplicationService#loadCandidates）也确实用它过滤排休与停用，
 * 唯独「用户在下单时自己指定了受约人」这条路径不经过派单，于是完全没拦——
 * 单能建、钱能付，到人休假那天才发现没人来。
 *
 * <p>不指定的情况（resourceIds 为空）仍然交给派单决定，本校验不介入：
 * 那里已有同一套过滤，重复校验只是多一次查询。
 */
@Tag("dev")
@DisplayName("下单：指定了受约资源时须校验该资源在时段内可约")
class OrderSubmitResourceAvailableTest {

    private static final Long SERVICE_ID = 990031L;
    private static final Long RESOURCE_ID = 77011L;
    private static final Long SLOT_ID = 88011L;
    private static final LocalDateTime START = LocalDateTime.of(2026, 10, 25, 9, 0);
    private static final LocalDateTime END = START.plusMinutes(30);

    private FeRsvOrderRepository orderRepository;
    private ResourceQueryGateway resourceGateway;
    private MockedStatic<LoginHelper> loginHelper;
    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        loginHelper = Mockito.mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(9001L);
        loginHelper.when(LoginHelper::getDeptId).thenReturn(9101L);

        orderRepository = mock(FeRsvOrderRepository.class);
        resourceGateway = mock(ResourceQueryGateway.class);
        SlotInventoryGateway inventoryGateway = mock(SlotInventoryGateway.class);
        FeRsvOrderDispatchRepository dispatchRepository = mock(FeRsvOrderDispatchRepository.class);

        ServiceConfigGateway configGateway = mock(ServiceConfigGateway.class);
        when(configGateway.load(SERVICE_ID))
                .thenReturn(ServiceBookingProfile.fallback(SERVICE_ID, BizFormEnum.BOOKING));

        OrderStateMachine stateMachine = mock(OrderStateMachine.class);
        when(stateMachine.targetOf(any(), any(), any())).thenReturn(OrderStatusEnum.SUBMITTED);

        OrderTransitionSupport transitionSupport = mock(OrderTransitionSupport.class);
        when(transitionSupport.now()).thenReturn(START.minusDays(1));
        when(transitionSupport.currentUserName()).thenReturn("测试用户");
        when(transitionSupport.parseStatus(any())).thenReturn(OrderStatusEnum.DRAFT);
        when(transitionSupport.transitTo(any(), any(), any(), any(), any()))
                .thenReturn(OrderStatusEnum.SUBMITTED);

        service = new OrderApplicationService(
                orderRepository,
                mock(FeRsvOrderTraceRepository.class),
                dispatchRepository,
                mock(FeRsvBlacklistRepository.class),
                mock(FeRsvWaitingRepository.class),
                configGateway,
                inventoryGateway,
                mock(CredentialGateway.class),
                resourceGateway,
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
    @DisplayName("指定了一个正在排休的受约人：拒绝下单")
    void rejectsUnavailableResource() {
        when(resourceGateway.isAvailable(eq(RESOURCE_ID), eq(START), eq(END))).thenReturn(false);

        assertThrows(ServiceException.class, () -> service.submit(cmd(List.of(RESOURCE_ID))),
                "指定了该时段不可约的受约人必须拦在下单前，而不是等人休假当天才发现没人来");

        verify(orderRepository, never()).insert(any(FeRsvOrder.class));
    }

    @Test
    @DisplayName("指定的受约人可约：正常下单")
    void acceptsAvailableResource() {
        when(resourceGateway.isAvailable(eq(RESOURCE_ID), eq(START), eq(END))).thenReturn(true);

        String orderId = service.submit(cmd(List.of(RESOURCE_ID)));

        assertNotNull(orderId, "资源可约时不应被拦下");
        verify(orderRepository).insert(any(FeRsvOrder.class));
    }

    @Test
    @DisplayName("多个受约人只要有一个不可约，整单拒绝（不允许部分成功）")
    void rejectsWhenAnyOfMultipleUnavailable() {
        Long other = 77012L;
        when(resourceGateway.isAvailable(eq(RESOURCE_ID), eq(START), eq(END))).thenReturn(true);
        when(resourceGateway.isAvailable(eq(other), eq(START), eq(END))).thenReturn(false);

        assertThrows(ServiceException.class, () -> service.submit(cmd(List.of(RESOURCE_ID, other))),
                "部分资源不可约时整单拒绝：建单只建了一半会让用户以为全部约上了");

        verify(orderRepository, never()).insert(any(FeRsvOrder.class));
    }

    @Test
    @DisplayName("未指定受约人：不校验，交给派单决定")
    void skipsCheckWhenNoResourceSpecified() {
        service.submit(cmd(List.of()));

        verify(resourceGateway, never()).isAvailable(anyLong(), any(), any());
        verify(orderRepository).insert(any(FeRsvOrder.class));
    }

    private static OrderSubmitCmd cmd(List<Long> resourceIds) {
        return new OrderSubmitCmd(SERVICE_ID, null, SLOT_ID, List.of(SLOT_ID), resourceIds,
                START, END, 1, null, null, null, null, "portal");
    }
}
