package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberMapSerializer;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 质量汇总（契约 QualitySummary）。counts 是「四性→灯色→数量」两层映射，
 * 数值必须保持 JSON number，全局 Number→String 会把嵌套 Map 数值变字符串，须显式处理。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "质量汇总")
public class IndQualitySummary {

    /** 四性 → 灯色 → 数量。整 Map 自定义序列化（支持嵌套），保证值是 JSON number */
    @JsonSerialize(using = IndNumberMapSerializer.class)
    private Map<String, Map<String, Integer>> counts;

    /** 全量质量矩阵行 */
    private List<IndQualityRow> matrix;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer totalIssues;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer closed;

    /** 闭环率 %，保留 1 位；无问题时取 100 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double closeRate;

    /** 当日新增问题数 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer newToday;
}
