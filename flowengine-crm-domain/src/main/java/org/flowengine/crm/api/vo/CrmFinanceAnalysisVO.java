package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 财务数据分析出参（按月一行，三个系列）。
 *
 * <p>20261106-chenweihua：原型《财务数据分析》是堆叠面积图，横轴 1~12 月，
 * 系列为成交金额 / 销售成本 / 销售利润 —— 三个值同行返回，前端一次取全，
 * 不用打三次 biz-comprehensive 再在前端拼（拼出来的月份并集与口径都对不上原型）。
 */
@Data
@Schema(description = "财务数据分析")
public class CrmFinanceAnalysisVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计周期（yyyy-MM） */
    @Schema(description = "统计周期")
    private String period;

    /** 成交金额 */
    @Schema(description = "成交金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal dealAmount;

    /** 销售成本 */
    @Schema(description = "销售成本")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal costAmount;

    /** 销售利润（成交金额 − 销售成本） */
    @Schema(description = "销售利润")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal profitAmount;
}
