package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerRebatePolicyCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.domain.query.FePartnerRebatePolicyQuery;

import java.util.List;

/**
 * 返利政策应用服务（契约 04 卷通用资源 rebatePolicy / 附录 A.37，company 档）。
 * 20261116-chenweihua：返利政策跨分公司统一，无归属列、豁免 owner 收敛。
 */
public interface FePartnerRebatePolicyService {

    PageResult<FePartnerRebatePolicy> page(int pageNum, int pageSize, FePartnerRebatePolicyQuery query);

    FePartnerRebatePolicy detail(Long id);

    Long create(PartnerRebatePolicyCmd cmd);

    void update(PartnerRebatePolicyCmd cmd);

    void remove(List<Long> ids);
}