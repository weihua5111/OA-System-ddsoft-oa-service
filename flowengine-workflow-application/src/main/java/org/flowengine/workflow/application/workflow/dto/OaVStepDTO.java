package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OA虚拟步骤 DTO - 兼容oa-jees…系统接口
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "OA虚拟步骤")
public class OaVStepDTO {
    private Long id;

    @Schema(description = "模型ID")
    private String modelid;

    @Schema(description = "步骤ID")
    private String stepid;

    @Schema(description = "虚拟步骤ID")
    private Integer vstepid;

    @Schema(description = "虚拟步骤名称")
    private String vstepname;

    @Schema(description = "类型: normal-普通, condition-条件, end-结束")
    private String type;

    @Schema(description = "条件表达式")
    private String conditionExpr;

    @Schema(description = "分配类型: user-指定用户, role-指定角色, dept-指定部门")
    private String assignType;

    @Schema(description = "分配值")
    private String assignValue;

    @Schema(description = "步骤配置JSON")
    private String stepConfig;
}
