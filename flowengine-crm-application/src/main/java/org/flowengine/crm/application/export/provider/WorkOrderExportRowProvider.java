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
        return workOrderRepository.selectPage(pageNum, pageSize, query);
    }
}