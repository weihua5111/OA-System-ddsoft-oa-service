package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CompetitorQuery;
import org.flowengine.crm.domain.repository.FeCrmCompetitorRepository;
import org.springframework.stereotype.Component;

/**
 * 竞争对手导出取数。
 *
 * <p>20261026-chenweihua：走竞争对手仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 CompetitorQuery；导出的范围必须与竞争对手列表页看到的完全一致。
 */
@Component("crmCompetitorExportRowProvider")
public class CompetitorExportRowProvider extends AbstractCrmExportRowProvider<CompetitorQuery> {

    private final FeCrmCompetitorRepository competitorRepository;

    public CompetitorExportRowProvider(FeCrmCompetitorRepository competitorRepository) {
        super("competitor", CompetitorQuery.class);
        this.competitorRepository = competitorRepository;
    }

    @Override
    protected PageResult<?> loadPage(CompetitorQuery query, int pageNum, int pageSize) {
        return competitorRepository.selectPage(pageNum, pageSize, query);
    }
}