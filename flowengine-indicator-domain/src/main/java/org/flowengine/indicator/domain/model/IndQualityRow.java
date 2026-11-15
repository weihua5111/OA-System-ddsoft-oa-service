package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 质量矩阵行（契约 QualityRow）。cells 是「四性→灯色」映射（green/yellow/red/gray）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "质量矩阵行")
public class IndQualityRow {

    private String indicatorId;

    private String indicatorName;

    private String unitId;

    private String unitName;

    private Map<String, String> cells;
}
