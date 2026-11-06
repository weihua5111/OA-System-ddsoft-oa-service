package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.service.CrmEmployeePerformanceApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.springframework.stereotype.Component;

/**
 * 员工绩效导出取数。
 *
 * <p>20261031-chenweihua：绩效端点返回全员（页签在客户端收敛），这里按导出的
 * 分页参数在内存里切片 —— 与列表页走的是**同一个应用服务**，
 * 所以导出的口径与页面上看到的完全一致（转化率分母为 0 时是空、排名并列同名次）。
 */
@Component("crmEmployeePerformanceExportRowProvider")
public class EmployeePerformanceExportRowProvider extends AbstractCrmExportRowProvider<CrmStatQuery> {

    private final CrmEmployeePerformanceApplicationService employeePerformanceService;

    public EmployeePerformanceExportRowProvider(CrmEmployeePerformanceApplicationService employeePerformanceService) {
        super("performance", CrmStatQuery.class);
        this.employeePerformanceService = employeePerformanceService;
    }

    @Override
    protected PageResult<?> loadPage(CrmStatQuery query, int pageNum, int pageSize) {
        return pageFromList(employeePerformanceService.employeePerformance(query), pageNum, pageSize);
    }
}
