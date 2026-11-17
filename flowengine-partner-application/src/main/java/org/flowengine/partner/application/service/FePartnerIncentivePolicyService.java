package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerIncentivePolicyCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;

import java.util.List;

/**
 * 统一激励政策应用服务（契约 04 卷专项族 incentive / 附录 A.49，company 档）。
 * 20261116-chenweihua：激励政策跨分公司统一，无归属列、豁免 owner 收敛；
 * 删除为软删（已有计提记录保留，契约 §4.2）。
 */
public interface FePartnerIncentivePolicyService {

    PageResult<FePartnerIncentivePolicy> page(int pageNum, int pageSize, FePartnerIncentivePolicyQuery query);

    FePartnerIncentivePolicy detail(Long id);

    Long create(PartnerIncentivePolicyCmd cmd);

    void update(PartnerIncentivePolicyCmd cmd);

    void remove(List<Long> ids);
}