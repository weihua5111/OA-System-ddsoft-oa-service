package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Builder;

import java.io.Serializable;

/**
 * 步骤用户VO - 对应前端 childUser 结构
 * 用于下一步骤选择中的用户信息
 */
@Data
@Builder
@Schema(description = "步骤用户信息")
public class StepUserVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private String id;

    @Schema(description = "用户名")
    private String name;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "登录账号")
    private String userName;

    @Schema(description = "用户头像URL")
    private String photo;

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "职位ID")
    private String positionId;

    @Schema(description = "职位名称")
    private String positionName;
}
