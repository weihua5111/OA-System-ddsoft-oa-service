package org.flowengine.reservation.application.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.application.cmd.OrderConfirmCmd;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.OrderVoAssembler;
import org.flowengine.reservation.application.support.ProviderNameSupport;
import org.flowengine.reservation.application.support.ReservationDataScopeResolver;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderSlot;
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
import org.flowengine.reservation.domain.valueobject.SlotReservation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 受约人确认时改期/改人，必须与改约走同一套库存与凭证处理。
 *
 * <p>20261009-audit：{@code applyHostModify} 原先只改 startTime/endTime/resourceId
 * 就直接流转，全文没有任何库存与凭证调用。而语义完全相同的另外两条路径都做了：
 * <ul>
 *   <li>{@code reschedule}：释放旧时段 → 改 → 重建时段明细 → 占新时段 → 重签凭证</li>
 *   <li>{@code reopen}：占位 → 重签凭证</li>
 * </ul>
 * 缺这两步的后果有两处，都不是「数据不好看」而是可被利用的不一致：
 * 一是时段已经挪走而库存还压在旧时段上，同一时段可以被卖两次（超卖）；
 * 二是凭证上的时间/受约人还是改之前的，旧二维码仍能核销通过。
 */
@Tag("dev")
@DisplayName("受约人确认：改期/改人须重占库存并重签凭证")
class OrderProviderConfirmModifyTest {

    private static final Long ORDER_ID = 88001L;
    private static final Long SERVICE_ID = 990003L;
    private static final Long OLD_SLOT_ID = 77001L;
    private static final Long NEW_SLOT_ID = 77002L;
    private static final LocalDateTime OLD_START = LocalDateTime.of(2026, 10, 20, 9, 0);
    private static final LocalDateTime NEW_START = LocalDateTime.of(2026, 10, 21, 14, 0);

    private FeRsvOrderRepository orderRepository;
    private SlotInventoryGateway slotInventoryGateway;
    private CredentialGateway credentialGateway;
    private FeRsvOrderDispatchRepository dispatchRepository;
    private MockedStatic<LoginHelper> loginHelper;
    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        loginHelper = Mockito.mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(9001L);
        loginHelper.when(LoginHelper::getDeptId).thenReturn(9101L);

        orderRepository = mock(FeRsvOrderRepository.class);
        slotInventoryGateway = mock(SlotInventoryGateway.class);
        credentialGateway = mock(CredentialGateway.class);
        dispatchRepository = mock(FeRsvOrderDispatchRepository.class);

        FeRsvOrder order = new FeRsvOrder()
            .setId(ORDER_ID)
            .setOrderNo("RSV20261020000001")
            .setServiceId(SERVICE_ID)
            .setStatus(OrderStatusEnum.ASSIGNED.getCode())
            .setSlotId(OLD_SLOT_ID)
            .setSlotDate(OLD_START.toLocalDate())
            .setStartTime(OLD_START)
            .setEndTime(OLD_START.plusMinutes(30))
            .setQuantity(1)
            .setApplicantUserId(9002L);
        when(orderRepository.selectById(ORDER_ID)).thenReturn(order);
        // 该单只占一个时段：明细表里就是它自己
        when(orderRepository.listSlots(ORDER_ID)).thenReturn(List.of(new FeRsvOrderSlot()
            .setOrderId(ORDER_ID).setSlotId(OLD_SLOT_ID).setQuantity(1)));

        ServiceConfigGateway serviceConfigGateway = mock(ServiceConfigGateway.class);
        when(serviceConfigGateway.load(SERVICE_ID)).thenReturn(ServiceBookingProfile
            .fallback(SERVICE_ID, BizFormEnum.BOOKING)
            // 受约人可改期改人，否则 confirmProvider 会先抛「不允许改」拦下，用例测不到库存
            .toBuilder().hostCanModify(true).build());

        OrderStateMachine stateMachine = mock(OrderStateMachine.class);
        when(stateMachine.targetOf(any(), any(), any())).thenReturn(OrderStatusEnum.CONFIRMED);

        OrderTransitionSupport transitionSupport = mock(OrderTransitionSupport.class);
        when(transitionSupport.now()).thenReturn(NEW_START.minusDays(1));
        when(transitionSupport.currentUserName()).thenReturn("测试用户");
        when(transitionSupport.parseStatus(anyString())).thenReturn(OrderStatusEnum.ASSIGNED);
        when(transitionSupport.transit(any(), any(), any(), any(), any(), any()))
            .thenReturn(OrderStatusEnum.CONFIRMED);

        service = new OrderApplicationService(
            orderRepository,
            mock(FeRsvOrderTraceRepository.class),
            dispatchRepository,
            mock(FeRsvBlacklistRepository.class),
            mock(FeRsvWaitingRepository.class),
            serviceConfigGateway,
            slotInventoryGateway,
            credentialGateway,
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
            mock(FeRsvFormDefRepository.class)
        );
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    @DisplayName("改期应先释放旧时段再占新时段，且时段明细要重建")
    void rescheduleByProviderReleasesOldSlotAndReservesNew() {
        service.confirm(new OrderConfirmCmd(ORDER_ID, "provider", true, "改到下午",
            NEW_START, null));

        // 旧时段必须让出去，否则旧时段一直被占，等于同时卖了两份
        verify(slotInventoryGateway).release(eq(ORDER_ID), anyList());
        // 新时段必须占上，否则这张单落在没人给它留位的时段上
        verify(slotInventoryGateway).reserve(eq(ORDER_ID), anyList());
        // 明细表要跟着改，否则释放/重占按旧明细算，两边对不上
        verify(orderRepository).deleteSlots(ORDER_ID);
        verify(orderRepository).insertSlots(anyList());
    }

    @Test
    @DisplayName("改期后凭证必须重签，旧二维码不该继续有效")
    void credentialReissuedAfterProviderReschedule() {
        service.confirm(new OrderConfirmCmd(ORDER_ID, "provider", true, "改到下午",
            NEW_START, null));

        verify(credentialGateway).reissue(eq(ORDER_ID), anyString(), anyString());
    }

    @Test
    @DisplayName("只改人不动时间时，不应动库存")
    void providerOnlyChangesResourceKeepsInventory() {
        service.confirm(new OrderConfirmCmd(ORDER_ID, "provider", true, "换人服务",
            null, 66601L));

        // 时间没动就重占库存会多扣一份名额，把时段占死
        verify(slotInventoryGateway, never()).reserve(eq(ORDER_ID), anyList());
        verify(slotInventoryGateway, never()).release(eq(ORDER_ID), anyList());
    }

    @Test
    @DisplayName("原时段应在改期动作之后被占回同一数量，不多扣")
    void reservedQuantityMatchesOrderQuantity() {
        service.confirm(new OrderConfirmCmd(ORDER_ID, "provider", true, "改到下午",
            NEW_START, null));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SlotReservation>> captor = ArgumentCaptor.forClass(List.class);
        verify(slotInventoryGateway).reserve(eq(ORDER_ID), captor.capture());
        List<SlotReservation> reservations = captor.getValue();
        assertEquals(1, reservations.size(), "本单只占一个时段，占位记录应只有一条");
        assertEquals(1, reservations.get(0).getQuantity(),
            "占用份数应等于订单份数，多扣会占死时段");
    }
}
