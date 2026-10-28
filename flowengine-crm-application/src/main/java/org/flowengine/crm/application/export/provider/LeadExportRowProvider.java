package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.LeadQuery;
import org.flowengine.crm.domain.repository.FeCrmLeadRepository;
import org.springframework.stereotype.Component;

/**
 * 线索导出取数。
 *
 * <p>20261026-chenweihua：走线索仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 LeadQuery；导出的范围必须与线索列表页看到的完全一致。
 */
@Component("crmLeadExportRowProvider")
public class LeadExportRowProvider extends AbstractCrmExportRowProvider<LeadQuery> {

    private final FeCrmLeadRepository leadRepository;

    public LeadExportRowProvider(FeCrmLeadRepository leadRepository) {
        super("lead", LeadQuery.class);
        this.leadRepository = leadRepository;
    }

    @Override
    protected PageResult<?> loadPage(LeadQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return leadRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 线索应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(LeadQuery query) {
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                query::getIsPublic,
                query::setIsPublic,
                true,
                true);
    }
}
