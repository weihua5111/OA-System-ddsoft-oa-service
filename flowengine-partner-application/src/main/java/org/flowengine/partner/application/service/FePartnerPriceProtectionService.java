package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPriceProtectionCmd;
import org.flowengine.partner.application.cmd.PartnerProtectionSettleCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;

import java.util.List;

/**
 * 价格保护应用服务（契约 04 卷 §4.3 / 附录 A.52，owner 档）。
 * 20261116-chenweihua：create 守卫保护期/库存范围/库存数量/原因（契约比 demo 严格从契约）；
 * settle 审批/结算（approved/rejected/settled），已结算幂等拦截。
 */
public interface FePartnerPriceProtectionService {

    PageResult<FePartnerPriceProtection> page(int pageNum, int pageSize, FePartnerPriceProtectionQuery query);

    FePartnerPriceProtection detail(Long id);

    Long create(PartnerPriceProtectionCmd cmd);

    void update(PartnerPriceProtectionCmd cmd);

    void remove(List<Long> ids);

    /** 审批/结算：status ∈ approved/rejected/settled；opinion 落附加列 */
    void settle(Long id, PartnerProtectionSettleCmd cmd);
}