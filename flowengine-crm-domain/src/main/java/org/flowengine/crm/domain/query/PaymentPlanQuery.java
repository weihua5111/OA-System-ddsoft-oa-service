package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.util.List;

/**
 * 回款计划查询条件。
 * 20261026-chenweihua：放 domain 层是因为基础设施层的仓储实现与应用层都要用它，
 * 放上层会形成反向依赖。
 *
 * <p>statuses 是为了逾期清单准备的：逾期 = 计划日期已过 且 状态 ∈ {pending, partial}，
 * 单个 status 字段表达不了「多状态」这一口径，多写两次查询再合并反而更慢。
 */
@Data
@Accessors(chain = true)
public class PaymentPlanQuery {

    /** 关键字：匹配计划单号、客户名称、订单号 */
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
     *
     * <p>20261030-chenweihua（BP-11）：回款单的「逾期状态」与「逾期天数」是订单级属性，
     * 要按本页回款单涉及的订单一次性把回款计划取回来算，而不是每行回查一次。
     */
    private List<Long> orderIds;

    /** 状态（单个） */
    private String status;

    /** 状态集合（多个），与 status 同时给时取并集 */
    private List<String> statuses;

    /** 计划日期起（含） */
    private LocalDate dateStart;

    /** 计划日期止（含） */
    private LocalDate dateEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;

    /** 回款期次 */
    private Integer period;

    /** 只查已过计划日且未收齐的期次（逾期状态筛选用） */
    private Boolean overdueOnly;

}
