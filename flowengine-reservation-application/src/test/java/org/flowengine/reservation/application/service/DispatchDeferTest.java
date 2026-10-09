package org.flowengine.reservation.application.service;

import org.flowengine.reservation.api.vo.DispatchResultVO;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.ProviderNameSupport;
import org.flowengine.reservation.domain.entity.FeRsvGrabPool;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderDispatch;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.service.DispatchEngine;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.DispatchRuleProfile;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 派单顺延测试（审计 P3-9）。
 * 20261009-chenweihua：fe_rsv_dispatch_rule.defer_times 一直只在装配时被读出来
 * （DefaultServiceConfigGateway 里 intOf(rule.getDeferTimes(), 2)），
 * 之后从无任何代码消费它——OrderStateMachine 的注释甚至写着「重派次数由应用层
 * 按 defer_times 控制」，但应用层并没有这段逻辑。结果是：不管配了几次顺延，
 * 第一轮没派到人就直接进抢单池或转人工。
 *
 * <p>顺延解决的是「暂时没人」而不是「永远没人」：热门医生 10 点全满，
 * 但 10:05 会有人完工。跳过顺延等于把本可自救的单直接抛给人工。
 */
@Tag("dev")
@DisplayName("派单：无人可派时按 defer_times 顺延")
class DispatchDeferTest {

    private static final Long ORDER_ID = 66001L;
    private static final Long SERVICE_ID = 990021L;
    private static final LocalDateTime START = LocalDateTime.of(2026, 10, 20, 10, 0);

    /** 已落库的顺延流水：下一轮派单要能数出「已经顺延过几次」 */
    private final List<FeRsvOrderDispatch> deferred = new ArrayList<>();
    private final List<FeRsvGrabPool> pools = new ArrayList<>();

    private FeRsvOrderRepository orderRepository;
    private FeRsvOrderDispatchRepository dispatchRepository;
    private OrderTransitionSupport transitionSupport;

    @BeforeEach
    void setUp() {
        deferred.clear();
        pools.clear();

        orderRepository = mock(FeRsvOrderRepository.class);
        when(orderRepository.selectById(ORDER_ID)).thenReturn(newOrder());

        dispatchRepository = mock(FeRsvOrderDispatchRepository.class);
        doAnswer(inv -> {
            FeRsvOrderDispatch row = inv.getArgument(0);
            if ("deferred".equals(row.getDispatchMode())) {
                deferred.add(row);
            }
            return 1;
        }).when(dispatchRepository).insertDispatch(any());
        // listDispatch 返回已落库的顺延流水（拷一份，避免被测代码改到测试自己的列表）
        when(dispatchRepository.listDispatch(anyLong())).thenAnswer(inv -> new ArrayList<>(deferred));
        doAnswer(inv -> {
            pools.add(inv.getArgument(0));
            return 1;
        }).when(dispatchRepository).insertGrabPool(any());

        transitionSupport = mock(OrderTransitionSupport.class);
        when(transitionSupport.now()).thenReturn(START.minusMinutes(30));
    }

    @Test
    @DisplayName("首轮无人可派：先顺延，不直接进池")
    void firstMissDefersInsteadOfEnteringPool() {
        DispatchResultVO vo = service(2).auto(ORDER_ID);

        assertEquals("deferred", vo.getOutcome(), "配了 2 次顺延，首轮没派到人应先顺延而不是直接兜底");
        assertEquals(1, deferred.size(), "顺延必须留痕，否则下一轮数不出已顺延几次");
        assertEquals(0, pools.size(), "顺延期间不能同时把单丢进抢单池，否则池里有个没人认领的死单");
    }

    @Test
    @DisplayName("顺延次数用尽后才走兜底")
    void fallsBackAfterDeferTimesExhausted() {
        DispatchApplicationService svc = service(2);
        assertEquals("deferred", svc.auto(ORDER_ID).getOutcome(), "第 1 次：顺延");
        assertEquals("deferred", svc.auto(ORDER_ID).getOutcome(), "第 2 次：仍在配额内，继续顺延");
        assertEquals(2, deferred.size());

        DispatchResultVO third = svc.auto(ORDER_ID);

        assertEquals("to_pool", third.getOutcome(), "顺延 2 次用尽后应转兜底");
        assertEquals(1, pools.size(), "兜底方式由规则决定，本例开启了抢单池");
    }

    @Test
    @DisplayName("顺延流水带次序，便于复盘「顺延几次才派出去」")
    void deferRecordsCarrySequence() {
        DispatchApplicationService svc = service(2);
        svc.auto(ORDER_ID);
        svc.auto(ORDER_ID);

        assertEquals(List.of(1, 2), deferred.stream().map(FeRsvOrderDispatch::getSeq).toList(),
                "顺延流水按次序递增，工作台才能还原每一次尝试");
    }

    @Test
    @DisplayName("defer_times=0：首轮直接兜底，不留顺延流水")
    void zeroDeferTimesFallsBackImmediately() {
        DispatchResultVO vo = service(0).auto(ORDER_ID);

        assertEquals("to_pool", vo.getOutcome(), "defer_times=0 表示不顺延，首轮就该兜底");
        assertTrue(deferred.isEmpty(), "没有顺延就不该留下顺延流水");
    }

    @Test
    @DisplayName("有可用受约人时不顺延，直接派出")
    void picksCandidateWithoutDeferring() {
        ResourceQueryGateway resourceGateway = mock(ResourceQueryGateway.class);
        when(resourceGateway.listCandidates(SERVICE_ID)).thenReturn(List.of(
                org.flowengine.reservation.domain.valueobject.ResourceCandidate.builder()
                        .resourceId(7001L).userId(8001L).resourceName("李医生")
                        .tags(List.of()).inFlightCount(0).score(90).build()));
        when(resourceGateway.isAvailable(any(), any(), any())).thenReturn(true);

        DispatchResultVO vo = service(2, resourceGateway).auto(ORDER_ID);

        assertEquals("dispatched", vo.getOutcome(), "有候选人就该派出，顺延不该抢在派单前面");
        assertTrue(deferred.isEmpty(), "成功派单不产生顺延流水");
    }

    private DispatchApplicationService service(int deferTimes) {
        ResourceQueryGateway resourceGateway = mock(ResourceQueryGateway.class);
        when(resourceGateway.listCandidates(SERVICE_ID)).thenReturn(List.of());
        return service(deferTimes, resourceGateway);
    }

    private DispatchApplicationService service(int deferTimes, ResourceQueryGateway resourceGateway) {
        ServiceConfigGateway configGateway = mock(ServiceConfigGateway.class);
        when(configGateway.load(SERVICE_ID))
                .thenReturn(ServiceBookingProfile.fallback(SERVICE_ID, BizFormEnum.BOOKING));
        when(configGateway.loadDispatchRule(SERVICE_ID)).thenReturn(rule(deferTimes));
        return new DispatchApplicationService(orderRepository, dispatchRepository, configGateway,
                resourceGateway, mock(OrderNotifySupport.class), mock(ProviderNameSupport.class),
                new DispatchEngine(), mock(OrderStateMachine.class), transitionSupport);
    }

    private static FeRsvOrder newOrder() {
        return new FeRsvOrder().setId(ORDER_ID).setServiceId(SERVICE_ID)
                .setBizForm(BizFormEnum.BOOKING.getCode())
                .setStartTime(START).setEndTime(START.plusMinutes(30)).setQuantity(1);
    }

    private static DispatchRuleProfile rule(int deferTimes) {
        return DispatchRuleProfile.builder()
                .mode("auto")
                .strategy("least_load")
                .matchTags(List.of())
                .maxDailyPerResource(0)
                .timeoutMin(30)
                .deferTimes(deferTimes)
                .claimPoolEnabled(true)
                .claimQualifyRule("service")
                .claimMinutes(5)
                .claimMaxPerPerson(0)
                .fallbackMode("to_manual")
                .build();
    }
}
