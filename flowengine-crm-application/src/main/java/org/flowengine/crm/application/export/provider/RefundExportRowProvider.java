package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.domain.query.RefundQuery;
import org.flowengine.crm.domain.repository.FeCrmRefundRepository;
import org.springframework.stereotype.Component;

/**
 * 退款单导出取数。
 *
 * <p>20261026-chenweihua：走退款单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 RefundQuery；导出的范围必须与退款单列表页看到的完全一致。
 *
 * <p>20261030-chenweihua（BP-11）：数据权限口径交给 {@link CrmFinanceSupport}，
 * 与列表页共用同一份实现。
 */
@Component("crmRefundExportRowProvider")
public class RefundExportRowProvider extends AbstractCrmExportRowProvider<RefundQuery> {

    private final FeCrmRefundRepository refundRepository;

    private final CrmFinanceSupport financeSupport;

    public RefundExportRowProvider(FeCrmRefundRepository refundRepository, CrmFinanceSupport financeSupport) {
        super("refund", RefundQuery.class);
        this.refundRepository = refundRepository;
        this.financeSupport = financeSupport;
    }

    @Override
    protected PageResult<?> loadPage(RefundQuery query, int pageNum, int pageSize) {
        RefundQuery effective = financeSupport.prepareRefundQuery(query);
        return refundRepository.selectPage(pageNum, pageSize, effective);
    }
}
