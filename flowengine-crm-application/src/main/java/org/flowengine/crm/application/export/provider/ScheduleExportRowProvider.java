package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.ScheduleQuery;
import org.flowengine.crm.domain.repository.FeCrmScheduleRepository;
import org.springframework.stereotype.Component;

/**
 * 日程导出取数。
 *
 * <p>20261026-chenweihua：走日程仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 ScheduleQuery；导出的范围必须与日程列表页看到的完全一致。
 */
@Component("crmScheduleExportRowProvider")
public class ScheduleExportRowProvider extends AbstractCrmExportRowProvider<ScheduleQuery> {

    private final FeCrmScheduleRepository scheduleRepository;

    public ScheduleExportRowProvider(FeCrmScheduleRepository scheduleRepository) {
        super("schedule", ScheduleQuery.class);
        this.scheduleRepository = scheduleRepository;
    }

    @Override
    protected PageResult<?> loadPage(ScheduleQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return scheduleRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 日程应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(ScheduleQuery query) {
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
