package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 考核评分（契约 AssessRow）。total 与 rank 是<b>读时现算</b>：
 * total = eff*0.6 + qual*0.4，rank 按 total 倒序。leaderScore 可空。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "考核评分")
public class IndAssessRow {

    private String unitId;

    private String unitName;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double eff;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double qual;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double coef;

    /** 综合得分 = eff*0.6 + qual*0.4 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double total;

    /** 领导评价得分，可空 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double leaderScore;

    /** 领导评价意见（选填） */
    private String leaderRemark;

    /** 排名，按 total 倒序，1 起 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer rank;
}
