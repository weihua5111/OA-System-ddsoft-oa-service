package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 激励交易流水列表查询条件（契约 04 卷通用资源 incentiveTxn / 附录 A.50，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerIncentiveTxnQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 伙伴 id 精确 */
    private Long partnerId;

    /** 交易类型精确：sell_in / sell_out / invoice */
    private String txnType;

    /** 期间精确 yyyy-MM */
    private String period;

    /** 关键字：产品 / 来源单据号模糊 */
    private String keyword;

    /** 排序字段（白名单：partnerId/txnType/period/product/qty/amount/txnDate/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
