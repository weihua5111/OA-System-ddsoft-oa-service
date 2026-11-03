package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 回款单查询条件。
 * 20261026-chenweihua：放 domain 层是因为基础设施层的仓储实现与应用层都要用它。
 */
@Data
@Accessors(chain = true)
public class PaymentQuery {

    /** 关键字：匹配回款单号、客户名称、订单号 */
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
     * 20261030-chenweihua（BP-09）：订单列表要显示「已回款金额」，
     * 一次把本页所有订单 id 传进来查一次，而不是每行查一次。
     */
    private List<Long> orderIds;

    /** 审批状态 */
    private String status;

    /** 回款方式 */
    private String method;

    /** 回款日期起（含） */
    private LocalDate dateStart;

    /** 回款日期止（含） */
    private LocalDate dateEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;

    /** 回款类型：full / partial */
    private String paymentType;

    /** 回款期次 */
    private Integer period;

    /**
     * 逾期状态：normal 正常 / overdue 逾期。
     *
     * <p>20261030-chenweihua（BP-11）：逾期是**订单级**属性（该订单的回款计划里有逾期期次），
     * 回款单表里没有这一列，故由应用层先查出逾期订单集合，再落到
     * {@link #overdueOrderIds} / {@link #excludeOverdueOrderIds} 上做两步查询。
     */
    private String overdueStatus;

    /** 逾期订单 id 集合（查「逾期」时用） */
    private List<Long> overdueOrderIds;

    /** 排除的逾期订单 id 集合（查「正常」时用；未挂订单的回款单也算正常） */
    private List<Long> excludeOverdueOrderIds;

    /** 提交时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTimeStart;

    /** 提交时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTimeEnd;

    /** 审批时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approveTimeStart;

    /** 审批时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approveTimeEnd;

}
