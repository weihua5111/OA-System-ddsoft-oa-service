package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 编号配置DTO
 */
@Data
@Schema(name = "SerialNumberConfigDTO", description = "编号配置DTO")
public class SerialNumberConfigDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "自动编号计数器起始值")
    private Integer autoBeginNumber;

    @Schema(description = "自动编号显示长度")
    private Integer autoNumberLength;

    @Schema(description = "自动工作名称表达式")
    private String workNameExpression;

    @Schema(description = "手动编号格式")
    private String manualFormat;
}
