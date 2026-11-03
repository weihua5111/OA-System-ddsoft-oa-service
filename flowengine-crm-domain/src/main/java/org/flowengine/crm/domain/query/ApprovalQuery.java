package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 审批单列表查询条件。
 * 20261026-chenweihua：筛选位放在 domain 层，infrastructure 与 application 都要用；
 * 放在 application 层会让基础设施层反向依赖应用层。
 *
 * <p><b>ownerId 不参与过滤</b>：审批单没有「负责人」概念，归属人语义由
 * applicantId（申请人）与 currentApproverId（当前审批人）承担。
 * 该字段保留只是为了全模块查询形状一致，避免各实体查询条件接口不统一。
 */
@Data
@Accessors(chain = true)
public class ApprovalQuery {

    /** 关键字：匹配审批单号 / 业务单据名称 */
    private String keyword;

    /** 保留字段：审批单无负责人语义，不参与过滤（见类注释） */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 申请部门 */
    private Long deptId;

    /** 申请时间起（含） */
    private LocalDate dateStart;

    /** 申请时间止（含） */
    private LocalDate dateEnd;

    /**
     * 审批时间起（含）。
     *
     * 20261103-chenweihua（BP-03）：原型的九张审批页都有「审批时间」筛选位，
     * 而原先只有申请时间一个日期区间位 —— 审批时间只能在前端内存里过滤当前这一页。
     */
    private LocalDate approveDateStart;

    /** 审批时间止（含） */
    private LocalDate approveDateEnd;

    /** 业务类型 */
    private String bizType;

    /**
     * 业务单据 id。
     * 20261026-chenweihua：订单提交审批时要反查「这张单对应的待审批审批单」，
     * 没有这个筛选位就只能把审批中的单子全捞出来在内存里比对，数据量一大就拖垮提交动作。
     */
    private Long bizId;

    /** 审批状态 */
    private String status;

    /** 申请人 */
    private Long applicantId;

    /** 当前审批人 */
    private Long currentApproverId;

    /* ---------------------------------------------------------------------
     * 办公申请单专有筛选位（BP-03）
     *
     * 20261103-chenweihua：原型每一列的表头上都带一个筛选下拉 ——
     * 请假类型 / 请假天数 / 请假原因 / 出差天数 / 出差原因 / 借款类型 /
     * 紧急状态 / 请示内容 / 拜访客户。
     * 这些字段此前只存在于 form_data(jsonb) 里，服务端一个都筛不了，
     * 页面只能把当前这一页拉回来在浏览器内存里过滤 —— 分页一多就漏数据。
     * 字段提升成真实列之后，这里补齐对应的筛选位。
     * --------------------------------------------------------------------- */

    /** 请假类型（等值） */
    private String leaveType;

    /** 请假天数（等值） */
    private BigDecimal leaveDays;

    /** 请假原因（模糊） */
    private String leaveReason;

    /** 出差天数（等值） */
    private BigDecimal travelDays;

    /** 出差原因（模糊） */
    private String travelReason;

    /** 借款类型（等值） */
    private String loanType;

    /** 紧急状态（等值）：一般 / 紧急 / 非常紧急 */
    private String urgency;

    /** 请示内容（模糊） */
    private String instructContent;

    /** 拜访客户（模糊） */
    private String visitCustomer;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
