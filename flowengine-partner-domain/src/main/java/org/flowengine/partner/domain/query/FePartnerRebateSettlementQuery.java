package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 返利结算单列表查询条件（契约 04 卷通用资源 rebateSettlement / 附录 A.38，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerRebateSettlementQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：经销商名 / 政策名模糊 */
    private String keyword;

    /** 期间精确 */
    private String period;

    /** 状态精确：calc / confirmed / paid */
    private String status;

    /** 排序字段（白名单：dealer/policy/period/base/rate/amount/status/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
