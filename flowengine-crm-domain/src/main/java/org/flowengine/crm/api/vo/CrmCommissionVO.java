package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 业绩提成出参（原型《业绩提成》8 列：姓名 / 所属部门 / 时间 / 成交订单 / 成交金额 / 回款金额 / 提成合计）。
 *
 * <p>20261031-chenweihua（BP-05a-2）：原先这一页只能拿到成交订单与成交金额，
 * 回款金额与提成合计永远显示「—」。本 VO 一次给全。
 *
 * <p><b>行粒度 = 人 × 月</b>：原型的「时间」列写的是月份（2019-04），
 * 所以每一行是「某个人在某一个月的提成」，不是「某个人一条」。
 *
 * <p><b>提成怎么算</b>（原型《提成规则说明》面板）：
 * <ul>
 *   <li>规则1（时间档）：按员工的入职年限 —— 第1年内 2%、第2年内 1.5%、第3年内及以上 1%；</li>
 *   <li>规则2（金额档）：按该行的回款金额 —— 10万以下 1%、10万-20万 2%、30万及以上 3%；</li>
 *   <li>两条规则同时满足时，<b>以合计金额最高者为准</b>。</li>
 * </ul>
 *
 * <p><b>缺数一律 null，不填 0</b>：
 * {@code entryDate} 为空（员工档案里既没有入职日期也没有账号创建时间）时，
 * 时间规则用不了，{@code timeRatio} 为 null，此时只按金额规则算，
 * {@code appliedRule} 记 {@code amount} —— 不拿别的规则冒充时间规则。
 *
 * <p>ownerId 是雪花 id，JSON 侧必须是字符串 —— 19 位十进制数超出 JS number 的安全整数范围。
 */
@Data
@Schema(description = "业绩提成")
public class CrmCommissionVO implements Serializable {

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

    /** 统计月份，格式 yyyy-MM */
    @Schema(description = "时间")
    private String period;

    /** 成交订单数（该月已审批通过的订单数） */
    @Schema(description = "成交订单")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer dealOrderCount;

    /** 成交金额（该月已审批通过的订单金额合计） */
    @Schema(description = "成交金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal dealAmount;

    /** 回款金额（该月已审批通过的回款单金额合计） */
    @Schema(description = "回款金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal paidAmount;

    /** 提成合计（两条规则取高后的金额） */
    @Schema(description = "提成合计")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal commissionAmount;

    /** 实际采用的入职基准日期；为空表示没有可用日期，时间规则不参与 */
    @Schema(description = "入职基准日期")
    private LocalDate entryDate;

    /** 入职基准日期的来源：entry_date / create_time / null */
    @Schema(description = "入职基准日期来源")
    private String entryDateSource;

    /** 时间规则比例（0.02 / 0.015 / 0.01）；为空表示时间规则不可用 */
    @Schema(description = "时间规则比例")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal timeRatio;

    /** 金额规则比例（0.01 / 0.02 / 0.025 / 0.03） */
    @Schema(description = "金额规则比例")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amountRatio;

    /**
     * 最终生效的规则：time（时间规则更高）/ amount（金额规则更高）/ both（两者相等）。
     * 只有一条规则可用时就是那一条的名字。
     */
    @Schema(description = "生效规则")
    private String appliedRule;
}
