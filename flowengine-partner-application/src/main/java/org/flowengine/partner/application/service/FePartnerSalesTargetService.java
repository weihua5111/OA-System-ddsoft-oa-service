package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerSalesTargetCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSalesTarget;
import org.flowengine.partner.domain.query.FePartnerSalesTargetQuery;

import java.math.BigDecimal;
import java.util.List;

/**
 * 销售目标应用服务（契约 03 卷通用资源 target / 附录 A.34 + §3.5 achievement，owner 档）。
 * 20261116-chenweihua：达成率按 partner_id+period 过滤后 sum(achieved)/sum(target)，比率 0–1。
 */
public interface FePartnerSalesTargetService {

    PageResult<FePartnerSalesTarget> page(int pageNum, int pageSize, FePartnerSalesTargetQuery query);

    FePartnerSalesTarget detail(Long id);

    Long create(PartnerSalesTargetCmd cmd);

    void update(PartnerSalesTargetCmd cmd);

    void remove(List<Long> ids);

    /** 达成率（比率 0–1，scale 4 HALF_UP；target 合计<=0 返回 0；不 clamp） */
    BigDecimal achievement(Long partnerId, String period);
}
