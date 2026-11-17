package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerDealAcceptCmd;
import org.flowengine.partner.application.cmd.PartnerDealAttributionCmd;
import org.flowengine.partner.application.cmd.PartnerOffPortalDealCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.domain.query.FePartnerOffPortalDealQuery;

import java.util.List;

/**
 * 门户外报备应用服务（契约 04 卷 §4.5 / 附录 A.56，owner 档）。
 * 20261116-chenweihua：受理守卫机会归因合计 ≤100%（排除自身、排除已驳回）
 * 与同客户保护期唯一性；归因调整同守卫（文案无「不能受理」后缀）。
 */
public interface FePartnerOffPortalDealService {

    PageResult<FePartnerOffPortalDeal> page(int pageNum, int pageSize, FePartnerOffPortalDealQuery query);

    FePartnerOffPortalDeal detail(Long id);

    Long create(PartnerOffPortalDealCmd cmd);

    void update(PartnerOffPortalDealCmd cmd);

    void remove(List<Long> ids);

    /** 受理/驳回：accepted=true → accepted（过双守卫）/ false → rejected */
    void accept(PartnerDealAcceptCmd cmd);

    /** 归因调整：类型/比例可选，比例 0–100 且机会合计 ≤100% */
    void attribution(Long id, PartnerDealAttributionCmd cmd);
}