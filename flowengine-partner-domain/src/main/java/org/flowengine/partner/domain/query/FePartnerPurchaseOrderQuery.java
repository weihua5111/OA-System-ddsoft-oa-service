package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 采购订单列表查询条件（契约 02 卷 §2.3，owner 档）。
 * scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 */
@Data
@Accessors(chain = true)
public class FePartnerPurchaseOrderQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 订单号模糊 */
    private String poNo;
    /** 供应商伙伴精确 */
    private Long partnerId;
    /** 状态精确 */
    private String status;
    /** 采购员模糊 */
    private String buyer;

    /** 排序字段（白名单：poNo/orderDate/promisedDate/totalAmount/status） */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}
