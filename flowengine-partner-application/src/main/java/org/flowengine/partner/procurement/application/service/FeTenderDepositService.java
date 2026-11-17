package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRegisterCmd;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRefundCmd;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.query.FeTenderDepositQuery;

/**
 * 投标保证金应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 缴纳/退还）。
 * 20261117-chenweihua：缴纳上限=项目估算价×2%（容差 0.0001）；退还利息=金额×0.0005。
 */
public interface FeTenderDepositService {

    PageResult<FeTenderDeposit> pageDeposit(int pageNum, int pageSize, FeTenderDepositQuery query);

    FeTenderDeposit register(TenderDepositRegisterCmd cmd);

    FeTenderDeposit refund(TenderDepositRefundCmd cmd);
}