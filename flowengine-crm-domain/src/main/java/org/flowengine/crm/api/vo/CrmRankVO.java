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
 * 销售排名出参。
 * 20261026-chenweihua：ownerId 是雪花 id，JSON 侧必须是字符串 ——
 * 19 位十进制数超出 JS number 的安全整数范围，按 number 传过去会丢精度。
 *
 * <p>deptName 允许为空：商机表与订单表只冗余了部门 id，没冗余部门名，
 * 部门名要回客户表取，该成员名下没有客户时就是空，此时宁可不填也不编一个部门名。
 */
@Data
@Schema(description = "销售排名")
public class CrmRankVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 排名，从 1 开始 */
    @Schema(description = "排名")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer rank;

    /** 归属人 id（雪花 id，JSON 侧为字符串） */
    @Schema(description = "归属人 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 归属人姓名 */
    @Schema(description = "归属人姓名")
    private String ownerName;

    /** 归属部门名称；该成员名下没有客户记录时为空 */
    @Schema(description = "归属部门名称")
    private String deptName;

    /** 归属部门 id（雪花 id，JSON 侧为字符串）；部门排名按它聚合 */
    @Schema(description = "归属部门 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 业绩金额合计。
     * 默认口径是已通过审批的订单金额合计；排名口径为「新增客户数」时，
     * 这里是客户表上的成交金额快照（total_amount）。
     */
    @Schema(description = "业绩金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /**
     * 业绩单据数。
     * 默认口径是订单数；排名口径为「新增客户数」时，这里是新增客户数。
     */
    @Schema(description = "业绩数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer count;

    /* ------------------------------------------------------------------
     * 以下字段是 20261031-chenweihua 为「8 个指标集」补的。
     * 原来 VO 只有 amount / count 两列，8 个指标集里 7 个拿不到自己的口径，
     * 全部回落成成交额排行 —— 同一个数字换 7 个名字展示。
     * 与该指标无关的字段保持 null（前端显示「—」），不填 0：
     * 填 0 等于对外宣称「这一项是 0」，与「这一项没有数据」是两回事。
     * ------------------------------------------------------------------ */

    /** 目标金额（成员业绩目标） */
    @Schema(description = "目标金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal targetAmount;

    /** 完成率 = 成交金额 ÷ 目标金额 */
    @Schema(description = "完成率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal finishRate;

    /** 成交金额占比 = 本行成交金额 ÷ 全体合计 */
    @Schema(description = "成交金额占比")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal dealRatio;

    /** 线索数量 */
    @Schema(description = "线索数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer leadCount;

    /** 商机数量 */
    @Schema(description = "商机数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer opportunityCount;

    /** 客户数量 */
    @Schema(description = "客户数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer customerCount;

    /** 订单数量 */
    @Schema(description = "订单数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer orderCount;

    /** 成交订单数 */
    @Schema(description = "成交订单数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer dealOrderCount;

    /** 成交产品数量 */
    @Schema(description = "成交产品数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer productCount;

    /** 平均客单价 = 成交金额 ÷ 成交订单数 */
    @Schema(description = "平均客单价")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal avgAmount;

    /** 回款金额（已审批通过的回款单合计） */
    @Schema(description = "回款金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal receivedAmount;

    /** 回款次数 */
    @Schema(description = "回款次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer paymentCount;

    /** 逾期回款期次数 */
    @Schema(description = "逾期数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer overdueCount;

    /** 开票金额 */
    @Schema(description = "开票金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal invoicedAmount;

    /** 开票数量 */
    @Schema(description = "开票数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer invoicedCount;

    /** 新增线索数 */
    @Schema(description = "新增线索")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer newLeadCount;

    /** 已转客户数 */
    @Schema(description = "已转客户")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer convertedCount;

    /** 线索转化率 = 已转客户 ÷ 新增线索 */
    @Schema(description = "转化率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal convertRate;

    /** 费用金额 */
    @Schema(description = "费用金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal expenseAmount;

    /** 利润额 = 成交金额 − 费用金额 */
    @Schema(description = "利润额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal profitAmount;

    /** 利润率 = 利润额 ÷ 成交金额 */
    @Schema(description = "利润率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal profitRate;

    /** 跟进次数 */
    @Schema(description = "跟进次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer followupCount;

    /** 拜访次数 */
    @Schema(description = "拜访次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer visitCount;

    /**
     * 签到次数（打卡记录条数，事实源：宿主 attendance_checkin_record）。
     *
     * <p>20261031-chenweihua（BP-05 收尾）：原先恒为 null，因为当时还没有考勤数据源；
     * 现在口径已接通。仍然是 {@code Integer} 而不是 int ——
     * 「源不可用」要能表达成 null（页面显示「—」），而不是填 0 说「没人签到」。
     */
    @Schema(description = "签到次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer signInCount;

    /** 呼出次数 */
    @Schema(description = "呼出次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer outCount;

    /** 有效呼出次数（呼出且接通） */
    @Schema(description = "有效呼出")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer validOutCount;

    /** 呼入次数 */
    @Schema(description = "呼入次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer inCount;

    /** 呼入累计时长（秒） */
    @Schema(description = "呼入时长")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer inDuration;

    /** 有效呼出累计时长（秒） */
    @Schema(description = "有效时长")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer validDuration;
}
