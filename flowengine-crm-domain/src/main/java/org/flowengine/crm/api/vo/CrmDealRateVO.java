package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 客户成交率分析出参（按月一行）。
 *
 * <p>20261031-chenweihua：原型《客户成交率分析》是 1~12 月的堆叠面积图，
 * 三个系列：首次成交率% / 续约率% / 流失率%。
 *
 * <p><b>三个口径</b>：
 * <ul>
 *   <li>首次成交率 = 当月首次成交客户数 ÷ 当月新增客户数；</li>
 *   <li>续约率 = 当月续约客户数 ÷ 截至上月有过成交的客户数；</li>
 *   <li>流失率 = 当月流失客户数 ÷ 截至当月累计客户数。</li>
 * </ul>
 * 分母为 0 时返回 null（页面显示「—」），不返回 0 ——
 * 「没有分母」和「比率真的是 0」是两回事。
 */
@Data
@Schema(description = "客户成交率分析")
public class CrmDealRateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计月份（yyyy-MM） */
    @Schema(description = "统计月份")
    private String month;

    /** 首次成交率（%） */
    @Schema(description = "首次成交率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal firstDealRate;

    /** 续约率（%） */
    @Schema(description = "续约率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal renewRate;

    /** 流失率（%） */
    @Schema(description = "流失率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal churnRate;
}
