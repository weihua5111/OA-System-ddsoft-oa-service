package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 B5 / B1）：回款计划的列表口径接线与越权收口测试。
 *
 * <p>口径本身对不对，由 {@link org.flowengine.crm.application.support.CrmFinanceSupportPaymentPlanScopeTest} 钉；
 * 这里钉的是<b>应用服务有没有真的把那份口径交给仓储</b> —— 此前 page / list / overdue
 * 三个入口都没调用 {@code preparePaymentPlanQuery}，只有导出取数调了，
 * 于是「导出按人收敛、列表给全量」，前端发的 scope 在列表侧被丢掉。
 * 分叉就分叉在「helper 写了、调用侧没用」这一步，所以用例只钉这一步。
 *
 * <p>另一半是越权：列表收敛之后，按 id 的单条操作必须同样收口，
 * 否则缝只是从「看得见改得动」挪到「看不见但照样改得动」。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class PaymentPlanApplicationServiceScopeTest {

    private static final Long PLAN_ID = 5001L;
    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    @Mock
    private FeCrmPaymentPlanRepository paymentPlanRepository;
    @Mock
    private FeCrmOrderRepository orderRepository;
    @Mock
    private CrmFinanceSupport financeSupport;

    private PaymentPlanApplicationService service;

    /** 手工装配：口径 helper 必须是注入给服务的那一个，才能对它打桩 */
    private PaymentPlanApplicationService service() {
        if (service == null) {
            service = new PaymentPlanApplicationService(paymentPlanRepository, orderRepository, financeSupport);
        }
        return service;
    }

    /** 收敛后的条件对象（与入参不同一个实例），用来证明「用的是返回值而不是原对象」 */
    private PaymentPlanQuery stubPrepareReturns(PaymentPlanQuery input, PaymentPlanQuery converged) {
        when(financeSupport.preparePaymentPlanQuery(input)).thenReturn(converged);
        return converged;
    }

    private static void asUser(Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(userId);
            login.when(LoginHelper::getDeptId).thenReturn(deptId);
            action.run();
        }
    }

    private static FeCrmPaymentPlan plan(Long ownerId, Long deptId) {
        FeCrmPaymentPlan plan = new FeCrmPaymentPlan();
        plan.setId(PLAN_ID);
        plan.setOwnerId(ownerId);
        plan.setDeptId(deptId);
        return plan;
    }

    @Test
    void 列表把收敛后的条件交给仓储_而不是原始条件() {
        PaymentPlanQuery input = new PaymentPlanQuery();
        PaymentPlanQuery converged = stubPrepareReturns(input, new PaymentPlanQuery());
        converged.setOwnerId(ME);
        when(paymentPlanRepository.selectPage(anyInt(), anyInt(), any(PaymentPlanQuery.class)))
                .thenReturn(PageResult.empty(1, 10));

        service().page(1, 10, input);

        ArgumentCaptor<PaymentPlanQuery> captor = ArgumentCaptor.forClass(PaymentPlanQuery.class);
        verify(paymentPlanRepository).selectPage(eq(1), eq(10), captor.capture());
        assertSame(converged, captor.getValue(), "仓储收到的必须是收敛后的那份条件");
        assertEquals(ME, captor.getValue().getOwnerId());
    }

    @Test
    void 列表不传条件也走口径() {
        PaymentPlanQuery converged = new PaymentPlanQuery();
        converged.setOwnerId(ME);
        stubPrepareReturns(null, converged);
        when(paymentPlanRepository.selectPage(anyInt(), anyInt(), any(PaymentPlanQuery.class)))
                .thenReturn(PageResult.empty(1, 10));

        service().page(2, 20, null);

        verify(paymentPlanRepository).selectPage(eq(2), eq(20), same(converged));
    }

    @Test
    void 下拉列表同样走口径() {
        PaymentPlanQuery input = new PaymentPlanQuery();
        PaymentPlanQuery converged = stubPrepareReturns(input, new PaymentPlanQuery());
        converged.setOwnerId(ME);
        when(paymentPlanRepository.selectList(converged)).thenReturn(List.of());

        service().list(input);

        verify(paymentPlanRepository).selectList(same(converged));
    }

    @Test
    void 逾期视图既设逾期条件也走口径() {
        PaymentPlanQuery input = new PaymentPlanQuery();
        // 逾期条件是服务自己写的，故这里原样回传同一个对象
        when(financeSupport.preparePaymentPlanQuery(input)).thenReturn(input);
        when(paymentPlanRepository.selectList(input)).thenReturn(List.of());

        service().overdue(input);

        assertEquals(List.of(PaymentPlanStatusEnum.PENDING.getCode(), PaymentPlanStatusEnum.PARTIAL.getCode()),
                input.getStatuses(), "逾期视图覆盖调用方的状态条件：逾期只认待回款/部分回款");
        assertEquals(LocalDate.now().minusDays(1), input.getDateEnd());
        verify(paymentPlanRepository).selectList(same(input));
    }

    @Test
    void 逾期视图不传条件也不空指针() {
        PaymentPlanQuery built = new PaymentPlanQuery();
        when(financeSupport.preparePaymentPlanQuery(any())).thenReturn(built);
        when(paymentPlanRepository.selectList(built)).thenReturn(List.of());

        service().overdue(null);

        verify(paymentPlanRepository).selectList(same(built));
    }

    @Test
    void 读别人的回款计划_403() {
        when(paymentPlanRepository.selectById(PLAN_ID)).thenReturn(plan(OTHER, OTHER_DEPT));
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = assertThrows(ServiceException.class, () -> service().detail(PLAN_ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该回款计划", ex.getMessage());
        });
    }

    @Test
    void 删别人的回款计划_403_且不落库() {
        when(paymentPlanRepository.selectById(PLAN_ID)).thenReturn(plan(OTHER, OTHER_DEPT));
        asUser(ME, MY_DEPT, () -> assertThrows(ServiceException.class, () -> service().remove(PLAN_ID)));
        verify(paymentPlanRepository, never()).deleteById(PLAN_ID);
    }

    @Test
    void 读自己的回款计划_放行() {
        when(paymentPlanRepository.selectById(PLAN_ID)).thenReturn(plan(ME, OTHER_DEPT));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(ME);
            service().detail(PLAN_ID);
        }
    }
}
