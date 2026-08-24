package org.flowengine.workflow.application.workflow.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程定义DTO - 与前端 FlowDefinition 接口对齐
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程定义")
public class FlowDefinitionDTO {
    @JsonProperty("id")
    @Schema(description = "流程定义ID")
    private String id;

    @JsonProperty("key")
    @Schema(description = "流程Key")
    private String key;

    @JsonProperty("name")
    @Schema(description = "流程名称")
    private String name;

    @JsonProperty("version")
    @Schema(description = "流程版本")
    private Integer version;

    @JsonProperty("status")
    @Schema(description = "流程状态")
    private String status;

    @JsonProperty("categoryId")
    @Schema(description = "流程分类ID")
    private String categoryId;

    @JsonProperty("categoryName")
    @Schema(description = "流程分类名称")
    private String categoryName;

    @JsonProperty("description")
    @Schema(description = "描述")
    private String description;

    @JsonProperty("deptId")
    @Schema(description = "管理部门ID")
    private String deptId;

    @JsonProperty("deptName")
    @Schema(description = "管理部门名称")
    private String deptName;

    @JsonProperty("creatorId")
    @Schema(description = "创建人ID")
    private String creatorId;

    @JsonProperty("creatorName")
    @Schema(description = "创建人名称")
    private String creatorName;

    @JsonProperty("createTime")
    @Schema(description = "创建时间")
    private String createTime;

    @JsonProperty("updateTime")
    @Schema(description = "更新时间")
    private String updateTime;

    @JsonProperty("externalUse")
    @Schema(description = "是否外部使用")
    private Boolean externalUse;

    @JsonProperty("startable")
    @Schema(description = "是否可发起")
    private Boolean startable;

    @JsonProperty("definitionId")
    @Schema(description = "定义ID(兼容)", deprecated = true)
    private Long definitionId;

    @JsonProperty("definitionKey")
    @Schema(description = "定义Key(兼容)", deprecated = true)
    private String definitionKey;

    @JsonProperty("definitionName")
    @Schema(description = "定义名称(兼容)", deprecated = true)
    private String definitionName;

    @JsonProperty("modelVersion")
    @Schema(description = "模型版本(兼容)", deprecated = true)
    private Integer modelVersion;

    @JsonProperty("category")
    @Schema(description = "分类(兼容)", deprecated = true)
    private String category;

    @JsonProperty("modelDesc")
    @Schema(description = "模型描述(兼容)", deprecated = true)
    private String modelDesc;

    @JsonProperty("createBy")
    @Schema(description = "创建人(兼容)", deprecated = true)
    private String createBy;

    @JsonProperty("createByName")
    @Schema(description = "创建人名称(兼容)", deprecated = true)
    private String createByName;

    @JsonProperty("createTimeStr")
    @Schema(description = "创建时间(兼容)", deprecated = true)
    private String createTimeStr;

    @JsonProperty("updateTimeStr")
    @Schema(description = "更新时间(兼容)", deprecated = true)
    private String updateTimeStr;
}