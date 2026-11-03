package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.flowengine.crm.domain.repository.FeCrmInvoiceRepository;
import org.springframework.stereotype.Component;

/**
 * 发票导出取数。
 *
 * <p>20261026-chenweihua：走发票仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 InvoiceQuery；导出的范围必须与发票列表页看到的完全一致。
 *
 * <p>20261030-chenweihua（BP-11）：数据权限口径与「订单归属人」聚合列都交给
 * {@link CrmFinanceSupport}，与列表页共用同一份实现。
 */
@Component("crmInvoiceExportRowProvider")
public class InvoiceExportRowProvider extends AbstractCrmExportRowProvider<InvoiceQuery> {

    private final FeCrmInvoiceRepository invoiceRepository;

    private final CrmFinanceSupport financeSupport;

    public InvoiceExportRowProvider(FeCrmInvoiceRepository invoiceRepository, CrmFinanceSupport financeSupport) {
        super("invoice", InvoiceQuery.class);
        this.invoiceRepository = invoiceRepository;
        this.financeSupport = financeSupport;
    }

    @Override
    protected PageResult<?> loadPage(InvoiceQuery query, int pageNum, int pageSize) {
        InvoiceQuery effective = financeSupport.prepareInvoiceQuery(query);
        PageResult<FeCrmInvoice> result = invoiceRepository.selectPage(pageNum, pageSize, effective);
        financeSupport.fillInvoiceAggregates(result.getRows());
        return result;
    }
}
