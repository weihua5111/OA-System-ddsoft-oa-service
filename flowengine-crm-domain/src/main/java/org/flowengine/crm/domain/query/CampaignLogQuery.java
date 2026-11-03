package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 营销活动日志查询条件。
 *
 * <p>20261030-chenweihua：日志只按活动收敛，不参与数据权限过滤 ——
 * 能看到活动详情的用户就应该看到该活动的日志，日志反过来再按人筛一次，
 * 会出现「活动在我名下但别人的日志我看不到」的错位。
 */
@Data
@Accessors(chain = true)
public class CampaignLogQuery {

    /** 所属活动 id（必填，由详情页带入） */
    private Long campaignId;
}
