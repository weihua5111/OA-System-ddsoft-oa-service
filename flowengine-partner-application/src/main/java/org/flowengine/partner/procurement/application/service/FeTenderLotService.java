package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderLotAwardCmd;
import org.flowengine.partner.procurement.application.cmd.TenderLotOpenCmd;
import org.flowengine.partner.procurement.application.view.LotSummary;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderLotQuery;

import java.util.List;

/**
 * 标段应用服务（契约 06 卷 §6.5.1 读/摘要 + §6.5.2 开标/定标 + §6.5.3 主档 CRUD）。
 * 20261117-chenweihua：开标后预建空评标记录（供抽取）；定标须已有评标报告。
 */
public interface FeTenderLotService {

    PageResult<FeTenderLot> pageLot(int pageNum, int pageSize, FeTenderLotQuery query);

    LotSummary summary(Long lotId);

    Long createLot(FeTenderLot entity);

    void updateLot(FeTenderLot entity);

    void deleteLot(List<Long> ids);

    FeTenderOpening open(TenderLotOpenCmd cmd);

    FeTenderAward award(TenderLotAwardCmd cmd);
}