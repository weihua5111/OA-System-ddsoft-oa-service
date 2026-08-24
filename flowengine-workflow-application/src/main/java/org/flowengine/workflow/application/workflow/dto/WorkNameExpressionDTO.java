package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 工作名称表达式数据传输对象
 */
@Data
@Schema(name = "WorkNameExpressionDTO", description = "工作名称表达式数据传输对象")
public class WorkNameExpressionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表达式ID")
    private Long id;

    @Schema(description = "流程定义ID")
    private String procId;

    @Schema(description = "表达式文本")
    private String expressionText;

    @Schema(description = "表达式名称")
    private String expressionName;

    @Schema(description = "是否默认")
    private Boolean isDefault;

    @Schema(description = "创建人")
    private Long createUser;
}
