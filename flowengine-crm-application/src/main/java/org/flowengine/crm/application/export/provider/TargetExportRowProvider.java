package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.TargetQuery;
import org.flowengine.crm.domain.repository.FeCrmTargetRepository;
import org.springframework.stereotype.Component;

/**
 * 业绩目标导出取数。
 *
 * <p>20261026-chenweihua：走业绩目标仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 TargetQuery；导出的范围必须与业绩目标列表页看到的完全一致。
 */
@Component("crmTargetExportRowProvider")
public class TargetExportRowProvider extends AbstractCrmExportRowProvider<TargetQuery> {

    private final FeCrmTargetRepository targetRepository;

    public TargetExportRowProvider(FeCrmTargetRepository targetRepository) {
        super("target", TargetQuery.class);
        this.targetRepository = targetRepository;
    }

    @Override
    protected PageResult<?> loadPage(TargetQuery query, int pageNum, int pageSize) {
        return targetRepository.selectPage(pageNum, pageSize, query);
    }
}