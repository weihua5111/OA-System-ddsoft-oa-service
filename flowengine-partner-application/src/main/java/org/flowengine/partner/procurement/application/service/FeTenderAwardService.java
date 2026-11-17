package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderAwardArchiveCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardHandoverCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardObjectCmd;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.query.FeTenderAwardQuery;

/**
 * 定标与公示应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 异议/归档/移交）。
 * 20261117-chenweihua：移交只回传草稿 id（HT-/PO-{lotId}-01），不写合同/订单既有模块。
 */
public interface FeTenderAwardService {

    PageResult<FeTenderAward> pageAward(int pageNum, int pageSize, FeTenderAwardQuery query);

    FeTenderAward object(TenderAwardObjectCmd cmd);

    FeTenderAward archive(TenderAwardArchiveCmd cmd);

    FeTenderAward handoverContract(TenderAwardHandoverCmd cmd);

    FeTenderAward handoverOrder(TenderAwardHandoverCmd cmd);
}