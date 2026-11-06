package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignRepository;
import org.springframework.stereotype.Component;

/**
 * 营销活动导出取数。
 *
 * <p>20261026-chenweihua：走营销活动仓储分页查询（零 XML、零裸 SQL），
 * 筛选条件映射成 CampaignQuery；导出的范围必须与营销活动列表页看到的完全一致。
 */
@Component("crmCampaignExportRowProvider")
public class CampaignExportRowProvider extends AbstractCrmExportRowProvider<CampaignQuery> {

    private final FeCrmCampaignRepository campaignRepository;

    public CampaignExportRowProvider(FeCrmCampaignRepository campaignRepository) {
        super("campaign", CampaignQuery.class);
        this.campaignRepository = campaignRepository;
    }

    @Override
    protected PageResult<?> loadPage(CampaignQuery query, int pageNum, int pageSize) {
        applyOwnerScope(query);
        return campaignRepository.selectPage(pageNum, pageSize, query);
    }

    /**
     * 列表数据权限收敛（契约 §2.2），口径与 {@code CampaignApplicationService} 一致。
     *
     * <p>20261106-chenweihua：这里原先只 import 了解析器却没调用 ——
     * 导出是全量取数，页面收敛而导出不收敛，等于把别人名下的活动整份写进文件带走。
     */
    private void applyOwnerScope(CampaignQuery query) {
        if (query == null) {
            return;
        }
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