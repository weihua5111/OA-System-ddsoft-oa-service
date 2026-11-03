package org.flowengine.crm.application.export.provider;

import org.flowengine.crm.api.vo.CrmCommissionVO;
import org.flowengine.crm.application.export.AbstractCrmExportRowProvider;
import org.flowengine.crm.application.service.CrmCommissionApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 业绩提成导出取数。
 *
 * <p>20261031-chenweihua：提成端点一次返回「人 × 月」的全量行（原型《业绩提成》
 * 的导出行数本来就有限），这里按导出的分页参数在内存里切片 ——
 * 与列表页走的是**同一个应用服务**，所以导出的口径与页面上看到的完全一致
 * （回款金额只算已审批通过、提成按两条规则取高）。
 *
 * <p><b>不用仓储重新算一遍</b>：提成规则的档位判定（入职年限 / 金额档 / 取高）
 * 在应用服务里，重算一遍就得把规则复制一份 —— 两份规则迟早对不上，
 * 而导出与页面不一致是用户最容易发现、也最不能接受的问题。
 */
@Component("crmCommissionExportRowProvider")
public class CommissionExportRowProvider extends AbstractCrmExportRowProvider<CrmStatQuery> {

    private final CrmCommissionApplicationService commissionService;

    public CommissionExportRowProvider(CrmCommissionApplicationService commissionService) {
        super("commission", CrmStatQuery.class);
        this.commissionService = commissionService;
    }

    @Override
    protected PageResult<?> loadPage(CrmStatQuery query, int pageNum, int pageSize) {
        List<CrmCommissionVO> all = commissionService.commission(query);
        int from = Math.min((pageNum - 1) * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());
        return PageResult.of(all.subList(from, to), all.size(), pageNum, pageSize);
    }
}
