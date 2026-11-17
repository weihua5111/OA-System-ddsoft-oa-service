package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 体外报备列表查询条件（契约 04 卷通用资源 offPortalDeal / 附录 A.56，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerOffPortalDealQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 伙伴 id 精确 */
    private Long partnerId;

    /** 状态精确：submitted / accepted / rejected */
    private String status;

    /** 关键字：客户名 / 机会号 / 报备伙伴名模糊 */
    private String keyword;

    /** 排序字段（白名单：partnerName/partnerId/customer/opportunityId/amount/status/submittedAt/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
