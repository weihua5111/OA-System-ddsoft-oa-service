package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.springframework.stereotype.Component;

/**
 * 审批单导出取数。
 *
 * <p>20261026-chenweihua：走审批单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ApprovalQuery；导出的范围必须与审批单列表页看到的完全一致。
 */
@Component("crmApprovalExportRowProvider")
public class ApprovalExportRowProvider extends AbstractCrmExportRowProvider<ApprovalQuery> {

    private final FeCrmApprovalRepository approvalRepository;

    public ApprovalExportRowProvider(FeCrmApprovalRepository approvalRepository) {
        super("approval", ApprovalQuery.class);
        this.approvalRepository = approvalRepository;
    }

    @Override
    protected PageResult<?> loadPage(ApprovalQuery query, int pageNum, int pageSize) {
        return approvalRepository.selectPage(pageNum, pageSize, query);
    }
}