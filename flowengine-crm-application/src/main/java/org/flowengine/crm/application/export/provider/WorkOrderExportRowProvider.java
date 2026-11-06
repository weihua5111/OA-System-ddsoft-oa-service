package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.WorkOrderQuery;
import org.flowengine.crm.domain.repository.FeCrmWorkOrderRepository;
import org.springframework.stereotype.Component;

/**
 * 工单导出取数。
 *
 * <p>20261026-chenweihua：走工单仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 WorkOrderQuery；导出的范围必须与工单列表页看到的完全一致。
 */
@Component("crmWorkOrderExportRowProvider")
public class WorkOrderExportRowProvider extends AbstractCrmExportRowProvider<WorkOrderQuery> {

    private final FeCrmWorkOrderRepository workOrderRepository;

    public WorkOrderExportRowProvider(FeCrmWorkOrderRepository workOrderRepository) {
        super("work-order", WorkOrderQuery.class);
        this.workOrderRepository = workOrderRepository;
    }

    @Override
    protected PageResult<?> loadPage(WorkOrderQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return workOrderRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2），口径与工单应用服务一致。
     *
     * <p>20261106-chenweihua：页面上看不到的工单不能出现在导出文件里。
     * 点名了发起人/受理人的筛选（页签或主管查下属）同样豁免，理由见应用服务。
     */
    private void applyOwnerScope(WorkOrderQuery query) {
        boolean explicitPersonFilter = query.getCreatorId() != null || query.getHandlerId() != null;
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getVisibleToId,
                query::setVisibleToId,
                query::getDeptId,
                query::setDeptId,
                null,
                null,
                true,
                true,
                explicitPersonFilter);
    }
}