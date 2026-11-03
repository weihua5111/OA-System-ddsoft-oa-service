package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.springframework.stereotype.Component;

/**
 * 回款计划模块的全量导出取数。
 *
 * <p>20261026-chenweihua：走仓储分页查询，筛选条件映射成 PaymentPlanQuery。
 *
 * <p>20261030-chenweihua（BP-11）：改走仓储 + {@link CrmFinanceSupport}，不再经过应用服务的 page() ——
 * 应用服务那层有分页上限（200），而导出每批取 1000 行，
 * 走应用服务会让导出在第一批之后就判定「取完了」，静默截断成 200 行。
 * 聚合列（未回款金额 / 逾期天数 / 订单总金额）与列表页共用同一份回填逻辑。
 */
@Component("crmPaymentPlanExportRowProvider")
public class PaymentPlanExportRowProvider extends AbstractCrmExportRowProvider<PaymentPlanQuery> {

    private final FeCrmPaymentPlanRepository paymentPlanRepository;

    private final CrmFinanceSupport financeSupport;

    public PaymentPlanExportRowProvider(FeCrmPaymentPlanRepository paymentPlanRepository,
                                        CrmFinanceSupport financeSupport) {
        super("payment-plan", PaymentPlanQuery.class);
        this.paymentPlanRepository = paymentPlanRepository;
        this.financeSupport = financeSupport;
    }

    @Override
    protected PageResult<?> loadPage(PaymentPlanQuery query, int pageNum, int pageSize) {
        PaymentPlanQuery effective = financeSupport.preparePaymentPlanQuery(query);
        PageResult<FeCrmPaymentPlan> result = paymentPlanRepository.selectPage(pageNum, pageSize, effective);
        financeSupport.fillPaymentPlanAggregates(result.getRows());
        return result;
    }
}
