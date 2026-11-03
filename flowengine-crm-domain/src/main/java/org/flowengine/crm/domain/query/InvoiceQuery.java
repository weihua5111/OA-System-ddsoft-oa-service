package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.util.List;

/**
 * 发票查询条件。
 * 20261026-chenweihua：放 domain 层是因为基础设施层的仓储实现与应用层都要用它。
 */
@Data
@Accessors(chain = true)
public class InvoiceQuery {

    /** 关键字：匹配发票号、发票代码、客户名称 */
    private String keyword;

    /** 负责人 id */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 部门 id */
    private Long deptId;

    /** 客户 id */
    private Long customerId;

    /** 订单 id */
    private Long orderId;

    /**
     * 多个订单 id（批量汇总用）。
     * 20261030-chenweihua（BP-09）：订单列表要显示「已开票金额」，
     * 一次把本页所有订单 id 传进来查一次，而不是每行查一次。
     */
    private List<Long> orderIds;

    /** 发票状态 */
    private String status;

    /** 发票类型 */
    private String invoiceType;

    /** 开票日期起（含） */
    private LocalDate dateStart;

    /** 开票日期止（含） */
    private LocalDate dateEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;

    /** 订单归属人 */
    private Long orderOwnerId;

}
