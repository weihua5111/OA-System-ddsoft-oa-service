package org.flowengine.crm.application.support;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mockStatic;

/**
 * 20261106-chenweihua（审计 B5）：回款计划数据范围口径测试。
 *
 * <p>意图：这里钉的是「回款计划与其余财务单据同一口径」。此前
 * {@code preparePaymentPlanQuery} 什么都不做，而导出取数走它、列表走应用服务，
 * 于是前端发的 {@code scope=mine} 在列表侧被丢掉 ——
 * 页面给全量、导出按人收敛，同一份筛选条件两处的行数对不上，
 * 且回款单页（收敛）与回款计划页（不收敛）对同一笔应收给出相反的答案。
 *
 * <p>契约 §2.2 的三条规则逐条钉住：默认档收敛到本人、显式条件优先不被口径覆盖、
 * 非超管请求 all 降级为 mine；再加一条业务语义：按客户 / 按订单看子资源时不收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CrmFinanceSupportPaymentPlanScopeTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;

    @Mock
    private FeCrmOrderRepository orderRepository;
    @Mock
    private FeCrmPaymentPlanRepository paymentPlanRepository;

    @InjectMocks
    private CrmFinanceSupport financeSupport;

    /** 以指定身份（是否为超管）执行一段代码 */
    private void asUser(boolean superAdmin, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(superAdmin);
            login.when(LoginHelper::getUserId).thenReturn(ME);
            action.run();
        }
    }

    @Test
    void 不传scope_按我的收敛_与回款单同一口径() {
        asUser(false, () -> {
            PaymentPlanQuery query = new PaymentPlanQuery();
            financeSupport.preparePaymentPlanQuery(query);
            assertEquals(ME, query.getOwnerId());
        });
    }

    @Test
    void 超管scope全部_不收敛() {
        asUser(true, () -> {
            PaymentPlanQuery query = new PaymentPlanQuery();
            query.setScope("all");
            financeSupport.preparePaymentPlanQuery(query);
            assertNull(query.getOwnerId());
        });
    }

    @Test
    void 非超管要全部_降级为我的_不能把全量放出去() {
        asUser(false, () -> {
            PaymentPlanQuery query = new PaymentPlanQuery();
            query.setScope("all");
            financeSupport.preparePaymentPlanQuery(query);
            assertEquals(ME, query.getOwnerId());
        });
    }

    @Test
    void 契约外的scope_按我的处理() {
        asUser(false, () -> {
            PaymentPlanQuery query = new PaymentPlanQuery();
            query.setScope("everything");
            financeSupport.preparePaymentPlanQuery(query);
            assertEquals(ME, query.getOwnerId());
        });
    }

    @Test
    void 显式传归属人_以传入值为准_口径不覆盖筛选条件() {
        asUser(false, () -> {
            PaymentPlanQuery query = new PaymentPlanQuery();
            query.setOwnerId(OTHER);
            query.setScope("mine");
            financeSupport.preparePaymentPlanQuery(query);
            assertEquals(OTHER, query.getOwnerId());
        });
    }

    @Test
    void 按客户看这一份计划_豁免收敛() {
        asUser(false, () -> {
            PaymentPlanQuery query = new PaymentPlanQuery();
            query.setCustomerId(6001L);
            financeSupport.preparePaymentPlanQuery(query);
            assertNull(query.getOwnerId());
        });
    }

    @Test
    void 按订单看这一份计划_豁免收敛() {
        asUser(false, () -> {
            PaymentPlanQuery byOrder = new PaymentPlanQuery();
            byOrder.setOrderId(6002L);
            financeSupport.preparePaymentPlanQuery(byOrder);
            assertNull(byOrder.getOwnerId());

            PaymentPlanQuery byOrders = new PaymentPlanQuery();
            byOrders.setOrderIds(List.of(6002L, 6003L));
            financeSupport.preparePaymentPlanQuery(byOrders);
            assertNull(byOrders.getOwnerId());
        });
    }

    @Test
    void 空条件_返回可用查询_不空指针() {
        PaymentPlanQuery query = financeSupport.preparePaymentPlanQuery(null);
        assertNotNull(query);
        // 拿不到登录人时给恒不匹配的归属值（契约 §2.2 规则三），而不是「不过滤」
        assertEquals(Long.valueOf(-1L), query.getOwnerId());
    }
}
