package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 质量规则配置（契约 QualityRule）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "质量规则")
public class IndQualityRule {

    private String nature;

    private String rule;

    private String item;
}
