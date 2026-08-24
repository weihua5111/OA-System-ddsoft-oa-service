package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 流程定义DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "流程定义DTO")
public class FlowDefinitionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String processDefinitionId;

    @Schema(description = "流程定义Key")
    private String processDefinitionKey;

    @Schema(description = "流程名称")
    private String processDefinitionName;

    @Schema(description = "流程版本")
    private Integer version;

    @Schema(description = "流程分类")
    private String category;

    @Schema(description = "流程描述")
    private String description;

    @Schema(description = "流程图标/颜色")
    private String icon;

    @Schema(description = "是否挂起: 0-激活, 1-挂起")
    private String suspensionState;

    @Schema(description = "部署时间")
    private String deploymentTime;

    @Schema(description = "表单Key")
    private String formKey;
}
