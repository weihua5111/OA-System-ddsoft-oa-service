package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程定义VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程定义")
public class ProcessDefinitionVO {
    @Schema(description = "流程ID")
    private String procId;

    @Schema(description = "流程Key")
    private String key;

    @Schema(description = "版本")
    private Integer version;

    @Schema(description = "流程名称")
    private String name;

    @Schema(description = "分类ID")
    private Long cateid;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "模型ID")
    private String modelId;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否最新版本")
    private Integer latest;

    @Schema(description = "创建时间")
    private String createTime;
}
