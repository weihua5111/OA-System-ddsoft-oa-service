package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 业务综合统计出参（按统计周期一行）。
 *
 * <p>20261031-chenweihua：原型《业务综合统计》是单系列柱状图，
 * 横轴 1~12 月，系列名跟着「指标」下拉走（跟进次数 / 成交金额 / 销售利润…）。
 */
@Data
@Schema(description = "业务综合统计")
public class CrmBizComprehensiveVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计周期（yyyy-MM） */
    @Schema(description = "统计周期")
    private String period;

    /** 指标值（金额类指标是金额，计数类指标是次数） */
    @Schema(description = "指标值")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal value;
}
