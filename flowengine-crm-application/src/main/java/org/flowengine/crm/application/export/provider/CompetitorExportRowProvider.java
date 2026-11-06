package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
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
        // 20261106-chenweihua：这里不接数据范围解析器，与竞争对手列表页口径一致 ——
        // 原型（开发级功能清单 §12.2）把竞品定义为公司级情报库，页面没有「我的/下属」页签，
        // 收敛到归属人会让客户详情里的竞品面板整块空掉。
        return competitorRepository.selectPage(pageNum, pageSize, query);
    }
}