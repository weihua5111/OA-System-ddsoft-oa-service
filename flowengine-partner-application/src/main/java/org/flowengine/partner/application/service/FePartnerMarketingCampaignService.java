package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerMarketingCampaignCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;

import java.util.List;

/**
 * 联合营销活动应用服务（契约 04 卷 §4.5 / 附录 A.55，owner 档）。
 * 20261116-chenweihua：create 强制 usedAmount/leads/conversion=0（后端算，不收前端值）；
 * settle 核销结算 → settled（无前置守卫，demo 同源）。
 */
public interface FePartnerMarketingCampaignService {

    PageResult<FePartnerMarketingCampaign> page(int pageNum, int pageSize, FePartnerMarketingCampaignQuery query);

    FePartnerMarketingCampaign detail(Long id);

    Long create(PartnerMarketingCampaignCmd cmd);

    void update(PartnerMarketingCampaignCmd cmd);

    void remove(List<Long> ids);

    /** 核销结算：status → settled，成功文案「活动已核销结算」 */
    void settle(Long id);
}