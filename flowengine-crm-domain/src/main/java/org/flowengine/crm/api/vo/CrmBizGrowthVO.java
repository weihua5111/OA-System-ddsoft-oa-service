package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 业务增长统计出参（按年份 + 月份一行）。
 *
 * <p>20261031-chenweihua：原型《业务增长统计》是分组柱状图，
 * 一个被选中的年份一根系列（图例写「2019年同比增长率%」），横轴 1~12 月。
 *
 * <p><b>增长率的口径</b>：同比 = 与去年同期比，环比 = 与上一周期比；
 * 基数为 0 时返回 null（页面显示「—」），不返回 0 ——
 * 「去年是 0，算不出增长率」和「增长率是 0」是两回事。
 */
@Data
@Schema(description = "业务增长统计")
public class CrmBizGrowthVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 年份 */
    @Schema(description = "年份")
    private Integer year;

    /** 统计月份（1~12） */
    @Schema(description = "月份")
    private Integer month;

    /** 增长率（%） */
    @Schema(description = "增长率")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal value;
}
