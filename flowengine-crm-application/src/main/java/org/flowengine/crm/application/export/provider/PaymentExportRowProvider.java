package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.springframework.stereotype.Component;

/**
 * 回款单导出取数。
 *
 * <p>20261026-chenweihua：走回款单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 PaymentQuery；导出的范围必须与回款单列表页看到的完全一致。
 */
@Component("crmPaymentExportRowProvider")
public class PaymentExportRowProvider extends AbstractCrmExportRowProvider<PaymentQuery> {

    private final FeCrmPaymentRepository paymentRepository;

    public PaymentExportRowProvider(FeCrmPaymentRepository paymentRepository) {
        super("payment", PaymentQuery.class);
        this.paymentRepository = paymentRepository;
    }

    @Override
    protected PageResult<?> loadPage(PaymentQuery query, int pageNum, int pageSize) {
        return paymentRepository.selectPage(pageNum, pageSize, query);
    }
}