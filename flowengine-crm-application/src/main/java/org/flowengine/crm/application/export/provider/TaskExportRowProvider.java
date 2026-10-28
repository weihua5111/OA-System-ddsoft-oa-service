package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.TaskQuery;
import org.flowengine.crm.domain.repository.FeCrmTaskRepository;
import org.springframework.stereotype.Component;

/**
 * 任务导出取数。
 *
 * <p>20261026-chenweihua：走任务仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 TaskQuery；导出的范围必须与任务列表页看到的完全一致。
 */
@Component("crmTaskExportRowProvider")
public class TaskExportRowProvider extends AbstractCrmExportRowProvider<TaskQuery> {

    private final FeCrmTaskRepository taskRepository;

    public TaskExportRowProvider(FeCrmTaskRepository taskRepository) {
        super("task", TaskQuery.class);
        this.taskRepository = taskRepository;
    }

    @Override
    protected PageResult<?> loadPage(TaskQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return taskRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径与 任务应用服务一致 ——
     * 导出的范围必须与列表页看到的相同，否则用户导出来的就是页面上看不到的数据。
     */
    private void applyOwnerScope(TaskQuery query) {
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
