package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.flowengine.crm.domain.repository.FeCrmInvoiceRepository;
import org.springframework.stereotype.Component;

/**
 * 发票导出取数。
 *
 * <p>20261026-chenweihua：走发票仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 InvoiceQuery；导出的范围必须与发票列表页看到的完全一致。
 */
@Component("crmInvoiceExportRowProvider")
public class InvoiceExportRowProvider extends AbstractCrmExportRowProvider<InvoiceQuery> {

    private final FeCrmInvoiceRepository invoiceRepository;

    public InvoiceExportRowProvider(FeCrmInvoiceRepository invoiceRepository) {
        super("invoice", InvoiceQuery.class);
        this.invoiceRepository = invoiceRepository;
    }

    @Override
    protected PageResult<?> loadPage(InvoiceQuery query, int pageNum, int pageSize) {
        return invoiceRepository.selectPage(pageNum, pageSize, query);
    }
}