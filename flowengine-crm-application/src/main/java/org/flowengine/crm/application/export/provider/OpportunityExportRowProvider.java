package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.OpportunityQuery;
import org.flowengine.crm.domain.repository.FeCrmOpportunityRepository;
import org.springframework.stereotype.Component;

/**
 * 商机导出取数。
 *
 * <p>20261026-chenweihua：走商机仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 OpportunityQuery；导出的范围必须与商机列表页看到的完全一致。
 */
@Component("crmOpportunityExportRowProvider")
public class OpportunityExportRowProvider extends AbstractCrmExportRowProvider<OpportunityQuery> {

    private final FeCrmOpportunityRepository opportunityRepository;

    public OpportunityExportRowProvider(FeCrmOpportunityRepository opportunityRepository) {
        super("opportunity", OpportunityQuery.class);
        this.opportunityRepository = opportunityRepository;
    }

    @Override
    protected PageResult<?> loadPage(OpportunityQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return opportunityRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 商机应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(OpportunityQuery query) {
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                null,
                null,
                true,
                true);
    }
}
