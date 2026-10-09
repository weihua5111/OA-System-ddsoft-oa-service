package org.flowengine.reservation.application.service;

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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 提交预约时首插单号必须以当日已单量为种子。
 * 20261007-chenweihua：联调实况——应用重启后本地序列归零，首插种子写死 0，
 * 生成的 RSV...000001 与当日已有订单（含软删行，单号仍占用唯一索引）撞
 * uk_rsv_order_no；且 PostgreSQL 事务一旦撞键即中止，撞键后再查计数只会拿到
 * 25P02，insertOrderWithRetry 的「取种子重插」在 PG 上执行不到。
 * 所以种子必须在首插前取好：断言首插单号序号 = 当日已消费最大序号 + 1。
 *
 * <p>20261009-audit：种子语义由「当日条数」改为「当日已消费的最大序号」
 * （OrderNoGenerator 修为 seq = max(seed, 水位) + 1，条数在序号有空洞时会低于最大序号），
 * 故本用例改钉 {@code maxSeqCreatedSince}。
 */
@Tag("dev")
@DisplayName("提交预约：首插单号带当日种子")
class OrderSubmitOrderNoTest {

    private static final Long CURRENT_USER = 9001L;
    /** 当日已消费的最大序号（含软删），作为首插种子 */
    private static final long TODAY_SEED = 3L;

    private FeRsvOrderRepository orderRepository;
    private MockedStatic<LoginHelper> loginHelper;
    private OrderApplicationService service;

    @BeforeEach
    void setUp() {
        loginHelper = Mockito.mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(CURRENT_USER);
        loginHelper.when(LoginHelper::getDeptId).thenReturn(9101L);

        orderRepository = mock(FeRsvOrderRepository.class);
        // 种子 = 当日已消费最大序号 3（含软删行，见 OrderNoSeedCountTest）
        when(orderRepository.maxSeqCreatedSince(any(LocalDateTime.class))).thenReturn(TODAY_SEED);
        when(orderRepository.countByApplicant(anyLong(), any(), any(), any(), anyList())).thenReturn(0L);

        OrderStateMachine stateMachine = mock(OrderStateMachine.class);
        when(stateMachine.targetOf(any(), any(), any()))
            .thenReturn(OrderStatusEnum.SUBMITTED);

        OrderTransitionSupport transitionSupport = mock(OrderTransitionSupport.class);
        when(transitionSupport.now()).thenReturn(LocalDateTime.of(2026, 10, 7, 10, 0));
        when(transitionSupport.currentUserName()).thenReturn("测试用户");
        when(transitionSupport.transitTo(any(), any(), any(), any(), anyString()))
            .thenReturn(OrderStatusEnum.SUBMITTED);

        ServiceConfigGateway serviceConfigGateway = mock(ServiceConfigGateway.class);
        when(serviceConfigGateway.load(anyLong()))
            .thenReturn(ServiceBookingProfile.fallback(990002L, BizFormEnum.BOOKING));

        service = new OrderApplicationService(
            orderRepository,
            mock(FeRsvOrderTraceRepository.class),
            mock(FeRsvOrderDispatchRepository.class),
            mock(FeRsvBlacklistRepository.class),
            mock(FeRsvWaitingRepository.class),
            serviceConfigGateway,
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
            mock(FeRsvFormDefRepository.class)
        );
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    @DisplayName("首插单号序号应为当日种子+1，而不是本地序列从 1 起")
    void firstInsertOrderNoCarriesTodaySeed() {
        service.submit(new OrderSubmitCmd(
            990002L, null, null, null, null,
            LocalDateTime.of(2026, 10, 8, 9, 0), LocalDateTime.of(2026, 10, 8, 10, 0),
            1, "{}", null, null, null, "portal"));

        ArgumentCaptor<FeRsvOrder> captor = ArgumentCaptor.forClass(FeRsvOrder.class);
        Mockito.verify(orderRepository).insert(captor.capture());
        String orderNo = captor.getValue().getOrderNo();
        // 当日最大序号为 3，新单应是第 4 号；若序号是 1 说明种子没生效，重启后会撞唯一索引
        assertTrue(orderNo.endsWith(String.format("%06d", TODAY_SEED + 1)),
            "首插单号序号应为种子+1，实际单号：" + orderNo);
        // 首插就取过种子（而不是撞键后才补查）
        Mockito.verify(orderRepository, Mockito.atLeastOnce())
            .maxSeqCreatedSince(any(LocalDateTime.class));
    }
}
