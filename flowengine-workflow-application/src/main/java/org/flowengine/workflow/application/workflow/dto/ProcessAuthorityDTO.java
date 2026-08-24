package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程权限DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程权限")
public class ProcessAuthorityDTO {
    @Schema(description = "权限ID")
    private String authorityId;

    @Schema(description = "流程ID")
    private String flowId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "权限类型")
    private Integer authorityType;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户登录名")
    private String userLoginName;

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "岗位ID")
    private String postId;

    @Schema(description = "岗位名称")
    private String postName;

    @Schema(description = "角色ID")
    private String roleId;

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "表达式")
    private String expression;
}
