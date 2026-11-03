package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.flowengine.crm.domain.repository.FeCrmReimbursementRepository;
import org.springframework.stereotype.Component;

/**
 * 报销单导出取数。
 *
 * <p>20261026-chenweihua：走报销单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ReimbursementQuery；导出的范围必须与报销单列表页看到的完全一致。
 *
 * <p>20261030-chenweihua（BP-11）：数据权限口径交给 {@link CrmFinanceSupport}
 * （报销单的归属维度是申请人 applicant_id），与列表页共用同一份实现。
 */
@Component("crmReimbursementExportRowProvider")
public class ReimbursementExportRowProvider extends AbstractCrmExportRowProvider<ReimbursementQuery> {

    private final FeCrmReimbursementRepository reimbursementRepository;

    private final CrmFinanceSupport financeSupport;

    public ReimbursementExportRowProvider(FeCrmReimbursementRepository reimbursementRepository,
                                           CrmFinanceSupport financeSupport) {
        super("reimbursement", ReimbursementQuery.class);
        this.reimbursementRepository = reimbursementRepository;
        this.financeSupport = financeSupport;
    }

    @Override
    protected PageResult<?> loadPage(ReimbursementQuery query, int pageNum, int pageSize) {
        ReimbursementQuery effective = financeSupport.prepareReimbursementQuery(query);
        PageResult<FeCrmReimbursement> result =
                reimbursementRepository.selectPage(pageNum, pageSize, effective);
        return result;
    }
}
