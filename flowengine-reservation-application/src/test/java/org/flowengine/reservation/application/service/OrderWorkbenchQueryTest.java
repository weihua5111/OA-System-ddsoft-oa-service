package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.enums.DataScopeEnum;
import org.flowengine.reservation.domain.repository.FeRsvBlacklistRepository;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.domain.repository.FeRsvWaitingRepository;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.domain.valueobject.OrderPageQuery;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderVoAssembler;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.ProviderNameSupport;
import org.flowengine.reservation.application.support.ReservationDataScopeResolver;
import org.flowengine.reservation.domain.gateway.CredentialGateway;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.gateway.SlotInventoryGateway;
import org.flowengine.reservation.domain.service.BookingRuleValidator;
import org.flowengine.reservation.domain.service.OrderNoGenerator;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工作台待办查询测试（Tab 语义与数据范围）。
 *
 * <p>20261007-chenweihua：这组用例锁的是一个已经上线的越权缺陷。
 * 受约人工作台四个 Tab（pending_confirm / pending_service / serving / finished）
 * 原先既没被后端 switch 识别、也没带 relatedUserId，导致四个 Tab 拿到的都是全量订单——
 * 页面上看不出任何异常，却让任何登录用户看到全部单据。这类问题没有异常可抓，
 * 只能靠用例把「Tab 必须落到个人范围」钉死。
 */
@Tag("dev")
@DisplayName("工作台待办查询")
class OrderWorkbenchQueryTest {

    /** 固定当前登录人，避免依赖真实登录态 */
    private static final Long CURRENT_USER = 9001L;

    private FeRsvOrderRepository orderRepository;
    private ReservationDataScopeResolver dataScopeResolver;
    private OrderApplicationService service;
    /** 受约人 Tab 会读当前登录人，单测无登录态，必须静态替换 LoginHelper */
    private MockedStatic<org.flowengine.common.satoken.utils.LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        loginHelper = Mockito.mockStatic(org.flowengine.common.satoken.utils.LoginHelper.class);
        loginHelper.when(org.flowengine.common.satoken.utils.LoginHelper::getUserId)
            .thenReturn(CURRENT_USER);

        orderRepository = mock(FeRsvOrderRepository.class);
        dataScopeResolver = mock(ReservationDataScopeResolver.class);
        when(orderRepository.selectPage(any(), anyInt(), anyInt()))
            .thenReturn(PageResult.of(List.of(), 0L, 1, 20));
        when(dataScopeResolver.resolveForSelf()).thenReturn(DataScopeFilter.builder()
            .scope(DataScopeEnum.SERVICE).userId(CURRENT_USER).serviceIds(List.of()).build());
        when(dataScopeResolver.resolveForAdminList()).thenReturn(DataScopeFilter.all());

        OrderVoAssembler voAssembler = mock(OrderVoAssembler.class);
        service = new OrderApplicationService(
            orderRepository,
            mock(FeRsvOrderTraceRepository.class),
            mock(FeRsvOrderDispatchRepository.class),
            mock(FeRsvBlacklistRepository.class),
            mock(FeRsvWaitingRepository.class),
            mock(ServiceConfigGateway.class),
            mock(SlotInventoryGateway.class),
            mock(CredentialGateway.class),
            mock(ResourceQueryGateway.class),
            mock(OrderNotifySupport.class),
            mock(ProviderNameSupport.class),
            mock(OrderTransitionSupport.class),
            mock(OrderStateMachine.class),
            mock(OrderNoGenerator.class),
            mock(BookingRuleValidator.class),
            voAssembler,
            dataScopeResolver,
            mock(org.flowengine.reservation.domain.repository.DeptScopeRepository.class),
            mock(FeRsvFormDefRepository.class)
        );
    }

    @AfterEach
    void tearDown() {
        // 静态 mock 不关闭会串到同线程的下一个测试类
        loginHelper.close();
    }

    /** 取出本次调用真正传给仓储的查询对象——断言落在最终 SQL 条件上，而不是中间变量 */
    private OrderPageQuery captureQuery() {
        ArgumentCaptor<OrderPageQuery> captor = ArgumentCaptor.forClass(OrderPageQuery.class);
        verify(orderRepository).selectPage(captor.capture(), anyInt(), anyInt());
        return captor.getValue();
    }

    /**
     * 取出第 index 次调用的查询对象。
     * 循环验证多个 Tab 时不能用 verify(恰好一次)——那只能覆盖第一个 Tab，
     * 后面三个 Tab 的条件根本没被断言，等于白测。
     */
    private OrderPageQuery captureQueryAt(int index) {
        ArgumentCaptor<OrderPageQuery> captor = ArgumentCaptor.forClass(OrderPageQuery.class);
        verify(orderRepository, Mockito.atLeast(index + 1)).selectPage(captor.capture(), anyInt(), anyInt());
        return captor.getAllValues().get(index);
    }

    @Test
    @DisplayName("受约人四 Tab 都必须按当前登录人过滤（越权回归锁）")
    void providerTabsAreScopedToCurrentUser() {
        List<String> tabs = List.of("pending_confirm", "pending_service", "serving", "finished");
        for (int i = 0; i < tabs.size(); i++) {
            String tab = tabs.get(i);
            service.workbenchPending(tab, null, null, 1, 20);
            OrderPageQuery q = captureQueryAt(i);
            assertNotNull(q.getRelatedUserId(), tab + " 未带 relatedUserId，会看到全量订单");
            assertEquals(CURRENT_USER, q.getRelatedUserId(), tab + " 的 relatedUserId 不是当前登录人");
            assertEquals(DataScopeEnum.SERVICE, q.getDataScope().getScope(),
                tab + " 未落到个人数据范围");
        }
    }

    @Test
    @DisplayName("取不到登录人时受约人 Tab 返回空列表，绝不回落到全量口径")
    void providerTabFailsClosedWhenLoginUserMissing() {
        // 无登录态时 currentUserId() 返回 null。若此时 relatedUserId 也为 null，
        // page() 会走 resolveForAdminList() —— 那等于把越权原样放回来。
        // 这条用例守的就是这个「fail-closed」：拿不到身份就不给数据。
        loginHelper.when(org.flowengine.common.satoken.utils.LoginHelper::getUserId)
            .thenThrow(new ServiceException("未登录"));
        for (String tab : List.of("pending_confirm", "pending_service", "serving", "finished")) {
            var vo = service.workbenchPending(tab, null, null, 1, 20);
            assertEquals(0L, vo.getTotal(), tab + " 取不到登录人时应返回空列表");
        }
        // 关键：一次都不能打到仓储——打到了就说明走了 page() 的全量回落
        verify(orderRepository, Mockito.never()).selectPage(any(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("派单员三 Tab 不限定个人——它们是岗位待办，靠部门数据权限划范围")
    void dispatcherTabsAreNotLimitedToSelf() {
        List<String> tabs = List.of("pending_accept", "pending_dispatch", "sla_warn");
        for (int i = 0; i < tabs.size(); i++) {
            service.workbenchPending(tabs.get(i), null, null, 1, 20);
            assertNull(captureQueryAt(i).getRelatedUserId(), tabs.get(i) + " 是岗位待办，不该被限定到个人");
        }
    }

    @Test
    @DisplayName("Tab 原样透传，不在应用层改写（映射责任在仓储的 switch）")
    void tabIsPassedThroughUntouched() {
        service.workbenchPending("serving", null, null, 1, 20);
        assertEquals("serving", captureQuery().getWorkbenchTab());
    }

    @Test
    @DisplayName("tab 为空时回落 pending_accept，不落 null")
    void blankTabFallsBackToPendingAccept() {
        service.workbenchPending("  ", null, null, 1, 20);
        assertEquals("pending_accept", captureQuery().getWorkbenchTab());
    }

    @Test
    @DisplayName("keyword 同时落到单号与申请人两个字段（模糊查询口径）")
    void keywordGoesToBothOrderNoAndApplicantName() {
        service.workbenchPending("pending_accept", "  张三  ", null, 1, 20);
        OrderPageQuery q = captureQuery();
        assertEquals("张三", q.getOrderNo());
        assertEquals("张三", q.getApplicantName());
    }

    @Test
    @DisplayName("分页参数为空时给默认值，不把null 透给仓储")
    void paginationFallsBackToDefaults() {
        service.workbenchPending("pending_accept", null, null, null, null);
        ArgumentCaptor<Integer> pageNum = ArgumentCaptor.forClass(Integer.class);
        ArgumentCaptor<Integer> pageSize = ArgumentCaptor.forClass(Integer.class);
        verify(orderRepository).selectPage(any(), pageNum.capture(), pageSize.capture());
        assertEquals(1, pageNum.getValue());
        assertEquals(20, pageSize.getValue());
    }

    @Test
    @DisplayName("未知 Tab 原样透传给仓储，由仓储决定降级策略")
    void unknownTabIsPassedThrough() {
        service.workbenchPending("tab_from_the_future", null, null, 1, 20);
        assertEquals("tab_from_the_future", captureQuery().getWorkbenchTab());
    }
}
