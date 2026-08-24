package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Tab1: 基本属性 - 效率评价规则项 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "效率评价规则项")
public class EfficiencyRuleDTO {
    private String operator;
    private Integer min;
    private Integer minTwo;
    private Integer starNum;
    private String starAlias;
    private String starAliasColor;
}
