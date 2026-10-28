package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 销售预测出参。
 * 20261026-chenweihua：month 用 yyyy-MM 文本而不是日期类型 ——
 * 预测是按月成柱的，前端拿到 "2026-11" 直接当轴标签，
 * 传日期还得在前端再截一次，多一步转换就多一处格式不一致的机会。
 */
@Data
@Schema(description = "销售预测")
public class CrmForecastVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 预测月份，格式 yyyy-MM */
    @Schema(description = "预测月份 yyyy-MM")
    private String month;

    /**
     * 该月预计成交的商机数。
     * 20261027-chenweihua：销售预测分析页是「时间 / 商机数量 / 预计销售金额 / 概率金额」，
     * 数量这一列让「金额变高」能分辨出是单子变多还是单价变高。
     */
    @Schema(description = "商机数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer count;

    /** 预计成交金额：按预计成交日期落在本月的商机金额合计 */
    @Schema(description = "预计金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal forecastAmount;

    /** 概率金额：预计金额按商机赢率加权后的金额 */
    @Schema(description = "概率金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal probabilityAmount;
}
