package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPricePolicyCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPricePolicy;
import org.flowengine.partner.domain.query.FePartnerPricePolicyQuery;

import java.util.List;

/**
 * 价格政策应用服务（契约 03 卷通用资源 pricePolicy / 附录 A.36，company 档）。
 * 20261116-chenweihua：价格政策跨分公司统一，无归属列、豁免 owner 收敛。
 */
public interface FePartnerPricePolicyService {

    PageResult<FePartnerPricePolicy> page(int pageNum, int pageSize, FePartnerPricePolicyQuery query);

    FePartnerPricePolicy detail(Long id);

    Long create(PartnerPricePolicyCmd cmd);

    void update(PartnerPricePolicyCmd cmd);

    void remove(List<Long> ids);
}
