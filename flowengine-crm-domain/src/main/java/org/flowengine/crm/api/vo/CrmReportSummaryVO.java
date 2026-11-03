package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 通用报表顶部统计条的一项。
 *
 * <p>20261030-chenweihua：value 用 BigDecimal 而不是 Object ——
 * 项目全局 Jackson 配置把所有 Number 序列化成字符串，
 * 前端拿到字符串会原样显示、不走金额与百分比格式化（见 {@code formatStat}），
 * 所以这里用属性级序列化器强制输出 JSON number。
 *
 * <p>label 必须与前端定义表的 {@code stats[].label} 逐字一致 ——
 * 前端是按 label 从统计条里取值的。
 */
@Data
@Schema(description = "通用报表统计条")
public class CrmReportSummaryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计项名称 */
    @Schema(description = "统计项名称")
    private String label;

    /** 统计项取值 */
    @Schema(description = "统计项取值")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal value;

    /** 单位（¥ / % / 条…） */
    @Schema(description = "单位")
    private String unit;

    public CrmReportSummaryVO() {
    }

    public CrmReportSummaryVO(String label, BigDecimal value, String unit) {
        this.label = label;
        this.value = value;
        this.unit = unit;
    }
}
