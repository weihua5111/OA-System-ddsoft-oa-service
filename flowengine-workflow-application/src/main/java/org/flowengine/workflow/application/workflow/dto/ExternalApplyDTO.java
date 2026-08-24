package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 外部申请步骤DTO
 */
@Data
@Schema(description = "外部申请步骤")
public class ExternalApplyDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流程ID */
    @Schema(description = "流程ID")
    private String procId;

    /** 流程名称 */
    @Schema(description = "流程名称")
    private String procName;

    /** 模型ID */
    @Schema(description = "模型ID")
    private String modelId;

    /** 分类ID */
    @Schema(description = "分类ID")
    private String categoryId;

    /** 第一个步骤ID */
    @Schema(description = "第一个步骤ID")
    private String firstStepId;

    /** 第一个步骤名称 */
    @Schema(description = "第一个步骤名称")
    private String firstStepName;

    /** 第一个步骤办理人 */
    @Schema(description = "第一个步骤办理人")
    private String firstStepAssignee;

    /** 表单Key */
    @Schema(description = "表单Key")
    private String formKey;

    /** 是否会签 */
    @Schema(description = "是否会签")
    private boolean multiInstance;

    /** 会签类型 */
    @Schema(description = "会签类型")
    private String multiInstanceType;

    /** 表单JSON */
    @Schema(description = "表单JSON")
    private String formJson;

    /** 步骤关系JSON */
    @Schema(description = "步骤关系JSON")
    private String nodeTableJson;

    /** 表单内容 */
    @Schema(description = "表单内容")
    private String formContent;
}
