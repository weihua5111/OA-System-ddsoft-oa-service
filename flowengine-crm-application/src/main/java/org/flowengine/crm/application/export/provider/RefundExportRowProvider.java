package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.RefundQuery;
import org.flowengine.crm.domain.repository.FeCrmRefundRepository;
import org.springframework.stereotype.Component;

/**
 * 退款单导出取数。
 *
 * <p>20261026-chenweihua：走退款单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 RefundQuery；导出的范围必须与退款单列表页看到的完全一致。
 */
@Component("crmRefundExportRowProvider")
public class RefundExportRowProvider extends AbstractCrmExportRowProvider<RefundQuery> {

    private final FeCrmRefundRepository refundRepository;

    public RefundExportRowProvider(FeCrmRefundRepository refundRepository) {
        super("refund", RefundQuery.class);
        this.refundRepository = refundRepository;
    }

    @Override
    protected PageResult<?> loadPage(RefundQuery query, int pageNum, int pageSize) {
        return refundRepository.selectPage(pageNum, pageSize, query);
    }
}