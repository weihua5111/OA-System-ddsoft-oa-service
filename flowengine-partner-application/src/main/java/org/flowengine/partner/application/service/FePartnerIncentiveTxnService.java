package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerIncentiveTxnCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;

import java.util.List;

/**
 * 激励交易流水应用服务（契约 04 卷专项族 incentive / 附录 A.50，owner 档）。
 * 20261116-chenweihua：txnType 收 sell_in/sell_out/invoice 三值；列表与单条操作均做 scope 收敛。
 */
public interface FePartnerIncentiveTxnService {

    PageResult<FePartnerIncentiveTxn> page(int pageNum, int pageSize, FePartnerIncentiveTxnQuery query);

    FePartnerIncentiveTxn detail(Long id);

    Long create(PartnerIncentiveTxnCmd cmd);

    void update(PartnerIncentiveTxnCmd cmd);

    void remove(List<Long> ids);
}