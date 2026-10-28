package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.flowengine.crm.domain.repository.FeCrmReimbursementRepository;
import org.springframework.stereotype.Component;

/**
 * 报销单导出取数。
 *
 * <p>20261026-chenweihua：走报销单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ReimbursementQuery；导出的范围必须与报销单列表页看到的完全一致。
 */
@Component("crmReimbursementExportRowProvider")
public class ReimbursementExportRowProvider extends AbstractCrmExportRowProvider<ReimbursementQuery> {

    private final FeCrmReimbursementRepository reimbursementRepository;

    public ReimbursementExportRowProvider(FeCrmReimbursementRepository reimbursementRepository) {
        super("reimbursement", ReimbursementQuery.class);
        this.reimbursementRepository = reimbursementRepository;
    }

    @Override
    protected PageResult<?> loadPage(ReimbursementQuery query, int pageNum, int pageSize) {
        return reimbursementRepository.selectPage(pageNum, pageSize, query);
    }
}