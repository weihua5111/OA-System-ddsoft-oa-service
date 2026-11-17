package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerRebateSettlementCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.query.FePartnerRebateSettlementQuery;

import java.util.List;

/**
 * 返利结算应用服务（契约 04 卷通用资源 rebateSettlement / 附录 A.38，owner 档）。
 * 20261116-chenweihua：policy 为政策名称文本；base 为结算基数；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerRebateSettlementService {

    PageResult<FePartnerRebateSettlement> page(int pageNum, int pageSize, FePartnerRebateSettlementQuery query);

    FePartnerRebateSettlement detail(Long id);

    Long create(PartnerRebateSettlementCmd cmd);

    void update(PartnerRebateSettlementCmd cmd);

    void remove(List<Long> ids);
}