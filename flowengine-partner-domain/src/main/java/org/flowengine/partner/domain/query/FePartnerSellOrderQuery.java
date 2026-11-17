package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 销售订单列表查询条件（契约 03 卷通用资源 sellOrder / 附录 A.39，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 由应用服务经 PartnerDataScopeResolver 收敛到 ownerId/deptId。
 * 注意与专项渠道订单（authorization/order）是两个资源。
 */
@Data
@Accessors(chain = true)
public class FePartnerSellOrderQuery {

    /** 数据范围：mine / dept / all（缺省 mine） */
    private String scope;
    /** 显式归属人过滤（优先于 scope，不叠加） */
    private Long ownerId;
    /** 显式部门过滤（优先于 scope，不叠加） */
    private Long deptId;

    /** 关键字：订单号 / 经销商名 模糊 */
    private String keyword;

    /** 订单状态精确：pending / confirmed / shipped / received */
    private String status;

    /** 排序字段（白名单：orderNo/dealer/amount/orderDate/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}