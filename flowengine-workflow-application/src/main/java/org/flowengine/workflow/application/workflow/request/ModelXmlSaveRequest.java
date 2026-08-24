package org.flowengine.workflow.application.workflow.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 保存模型XML请求
 */
@Data
@Schema(description = "保存模型XML请求")
public class ModelXmlSaveRequest {

    @NotBlank(message = "XML内容不能为空")
    @Schema(description = "BPMN XML内容")
    private String xml;

    @Schema(description = "SVG图形")
    private String svgXml;
}
