package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 销售漏斗出参。
 * 20261026-chenweihua：stage 与 label 同时给出 ——
 * stage 是契约 §3.4 固定的枚举 code（前端要按 code 做筛选与配色），
 * label 是同一枚举的中文名（前端直接渲染，避免每个页面各维护一份中文文案而与后端漂移）。
 *
 * <p><b>六个阶段恒定输出</b>：某阶段没有商机时数量为 0 而不是不出这一行 ——
 * 漏斗图按阶段顺序绘制，缺一行会让前端把后续阶段的顺序顶上来，
 * 看上去就是「需求确认比初步接洽多」，比数据缺失更难解释。
 */
@Data
@Schema(description = "销售漏斗")
public class CrmFunnelVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 销售阶段 code：initial / need / quote / negotiate / won / lost */
    @Schema(description = "销售阶段编码")
    private String stage;

    /** 销售阶段中文名 */
    @Schema(description = "销售阶段名称")
    private String label;

    /** 该阶段的商机数 */
    @Schema(description = "商机数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer count;

    /** 该阶段的商机金额合计 */
    @Schema(description = "商机金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /**
     * 概率金额：金额按赢率加权后的合计（预计签单金额 × 成交机率）。
     * 20261027-chenweihua：漏斗分析页与销售预测页都要这一列，
     * 两处口径必须一致（同一套加权算法），否则同一个月份在两页上金额对不上。
     */
    @Schema(description = "概率金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal probabilityAmount;

    /**
     * 转化率（百分数，保留两位小数）。
     * 口径：本阶段数量 ÷ 上一阶段数量；首阶段为 100%；分母为 0 时取 0。
     */
    @Schema(description = "阶段转化率（百分数）")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal conversionRate;
}
