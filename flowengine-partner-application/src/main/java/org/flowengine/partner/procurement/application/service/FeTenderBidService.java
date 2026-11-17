package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderBidSubmitCmd;
import org.flowengine.partner.procurement.application.cmd.TenderBidWithdrawCmd;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.query.FeTenderBidQuery;

/**
 * 投标应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 递交/撤回）。
 * 20261117-chenweihua：逾期递交先落 rejected + 拒收原因再报 code500；version 递交递增（乐观锁）。
 */
public interface FeTenderBidService {

    PageResult<FeTenderBid> pageBid(int pageNum, int pageSize, FeTenderBidQuery query);

    FeTenderBid submit(TenderBidSubmitCmd cmd);

    FeTenderBid withdraw(TenderBidWithdrawCmd cmd);
}