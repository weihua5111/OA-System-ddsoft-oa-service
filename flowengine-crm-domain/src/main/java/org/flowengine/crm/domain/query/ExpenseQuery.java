package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 费用查询条件。
 * 20261026-chenweihua：放 domain 层是因为基础设施层的仓储实现与应用层都要用它。
 */
@Data
@Accessors(chain = true)
public class ExpenseQuery {

    /** 关键字：匹配费用单号、客户名称、商机名称 */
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

    /** 商机 id */
    private Long opportunityId;

    /** 订单 id */
    private Long orderId;

    /** 报销状态 */
    private String status;

    /** 费用类型 */
    private String expenseType;

    /** 费用发生日期起（含） */
    private LocalDate dateStart;

    /** 费用发生日期止（含） */
    private LocalDate dateEnd;
}
