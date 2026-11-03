package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.springframework.stereotype.Component;

/**
 * 回款单导出取数。
 *
 * <p>20261026-chenweihua：走回款单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 PaymentQuery；导出的范围必须与回款单列表页看到的完全一致。
 *
 * <p>20261030-chenweihua（BP-11）：数据权限口径与聚合列都交给 {@link CrmFinanceSupport}，
 * 与列表页共用同一份实现 —— 否则「页面上是 6 行、导出里是全量」这类分叉极难定位。
 *
 * <p><b>不经过应用服务的 page()</b>：那一层有分页上限（200），
 * 而导出每批取 1000 行；走应用服务会让导出在第一批之后就判定「取完了」，
 * 静默截断成 200 行。
 */
@Component("crmPaymentExportRowProvider")
public class PaymentExportRowProvider extends AbstractCrmExportRowProvider<PaymentQuery> {

    private final FeCrmPaymentRepository paymentRepository;

    private final CrmFinanceSupport financeSupport;

    public PaymentExportRowProvider(FeCrmPaymentRepository paymentRepository, CrmFinanceSupport financeSupport) {
        super("payment", PaymentQuery.class);
        this.paymentRepository = paymentRepository;
        this.financeSupport = financeSupport;
    }

    @Override
    protected PageResult<?> loadPage(PaymentQuery query, int pageNum, int pageSize) {
        PaymentQuery effective = financeSupport.preparePaymentQuery(query);
        PageResult<FeCrmPayment> result = paymentRepository.selectPage(pageNum, pageSize, effective);
        financeSupport.fillPaymentAggregates(result.getRows());
        return result;
    }
}
