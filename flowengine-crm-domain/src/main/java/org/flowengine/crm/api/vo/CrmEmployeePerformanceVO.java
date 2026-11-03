package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 员工绩效出参（原型《员工绩效》20 列）。
 *
 * <p>20261031-chenweihua（BP-05）：原先这一页是拿「销售排名」端点的三个口径
 * （amount / count / customer）在前端拼出来的，只能填出 6 列，
 * 其余 14 列永远显示「—」。本 VO 一次给出全部 20 列。
 *
 * <p><b>缺数一律为 null，不填 0</b>：填 0 等于对外宣称「这一项是 0」，
 * 与「这一项没有数据」是两回事（页面把 null 显示成「—」）。
 * 目前仍为 null 的两项：
 * <ul>
 *   <li>{@code checkinRecordCount} 签到记录 —— 考勤数据在宿主 attendance 模块，
 *       CRM 域不重复建表，本轮由前端批量取一次后按人计数填；</li>
 *   <li>{@code commissionAmount} 提成金额 —— 需要按笔回款算提成档位，
 *       单独由提成端点给出（BP-05a-2）。</li>
 * </ul>
 *
 * <p>ownerId 是雪花 id，JSON 侧必须是字符串 —— 19 位十进制数超出 JS number 的安全整数范围。
 */
@Data
@Schema(description = "员工绩效")
public class CrmEmployeePerformanceVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 员工 id（雪花 id，JSON 侧为字符串） */
    @Schema(description = "员工 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 员工姓名 */
    @Schema(description = "员工姓名")
    private String ownerName;

    /** 所属部门 id（雪花 id，JSON 侧为字符串） */
    @Schema(description = "所属部门 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 所属部门名称 */
    @Schema(description = "所属部门")
    private String deptName;

    /** 新增客户数（统计区间内新建的客户） */
    @Schema(description = "新增客户")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer newCustomerCount;

    /** 成交客户数（统计区间内成交订单涉及的去重客户数） */
    @Schema(description = "成交客户")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer dealCustomerCount;

    /** 转化率 = 成交客户 ÷ 新增客户（百分数）；新增客户为 0 时为 null（算不出，不是 0%） */
    @Schema(description = "转化率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal conversionRate;

    /** 联系记录数（通话记录：呼出 + 呼入） */
    @Schema(description = "联系记录")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer contactRecordCount;

    /** 签到记录数；宿主考勤模块的数据，CRM 域暂不取 */
    @Schema(description = "签到记录")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer checkinRecordCount;

    /** 新增商机数 */
    @Schema(description = "新增商机")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer newOpportunityCount;

    /** 新增线索数 */
    @Schema(description = "新增线索")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer newLeadCount;

    /** 新增订单数（含未审批） */
    @Schema(description = "新增订单")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer newOrderCount;

    /** 成交订单数（已审批通过的订单） */
    @Schema(description = "成交订单")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer dealOrderCount;

    /** 成交金额（已审批通过的订单金额合计） */
    @Schema(description = "成交金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal dealAmount;

    /** 未收款金额 = 成交金额 − 已收款金额，下限取 0 */
    @Schema(description = "未收款金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal unpaidAmount;

    /** 已收款金额（已审批通过的回款单合计） */
    @Schema(description = "已收款金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal paidAmount;

    /** 退款金额（已审批通过的退款单合计） */
    @Schema(description = "退款金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal refundAmount;

    /** 发票金额（已开具的发票合计） */
    @Schema(description = "发票金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal invoiceAmount;

    /** 费用金额（不论是否已报销） */
    @Schema(description = "费用金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal expenseAmount;

    /** 提成金额；提成规则按笔回款算档位，本轮为 null */
    @Schema(description = "提成金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal commissionAmount;

    /** 销量排名（按成交订单数，从 1 开始） */
    @Schema(description = "销量排名")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer salesRank;

    /** 回款排名（按回款金额，从 1 开始） */
    @Schema(description = "回款排名")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer paymentRank;
}
