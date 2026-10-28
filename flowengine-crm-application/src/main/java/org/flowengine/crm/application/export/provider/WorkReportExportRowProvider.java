package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.WorkReportQuery;
import org.flowengine.crm.domain.repository.FeCrmWorkReportRepository;
import org.springframework.stereotype.Component;

/**
 * 工作报告导出取数。
 *
 * <p>20261026-chenweihua：走工作报告仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 WorkReportQuery；导出的范围必须与工作报告列表页看到的完全一致。
 */
@Component("crmWorkReportExportRowProvider")
public class WorkReportExportRowProvider extends AbstractCrmExportRowProvider<WorkReportQuery> {

    private final FeCrmWorkReportRepository workReportRepository;

    public WorkReportExportRowProvider(FeCrmWorkReportRepository workReportRepository) {
        super("work-report", WorkReportQuery.class);
        this.workReportRepository = workReportRepository;
    }

    @Override
    protected PageResult<?> loadPage(WorkReportQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return workReportRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 工作报告应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(WorkReportQuery query) {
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
