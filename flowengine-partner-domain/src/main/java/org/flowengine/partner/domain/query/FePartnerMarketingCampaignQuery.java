package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 联合营销活动列表查询条件（契约 04 卷通用资源 marketingCampaign / 附录 A.55，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerMarketingCampaignQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 伙伴 id 精确 */
    private Long partnerId;

    /** 活动类型精确：tcma / mdf_coop */
    private String type;

    /** 状态精确：draft / running / settled / closed */
    private String status;

    /** 关键字：活动名称模糊 */
    private String keyword;

    /** 排序字段（白名单：name/partnerId/type/budget/usedAmount/status/startDate/endDate/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
