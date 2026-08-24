package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Tab1: 基本属性 - 可见性配置 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "可见性配置")
public class VisibilityConfigDTO {
    private String stepShow;
    private String stepAttShow;
    private String opinionShow;
    private List<String> showStepList;
    private List<String> showAttStepList;
    private List<String> showOpinionStepList;
}
