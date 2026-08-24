package org.flowengine.application.dept.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.flowengine.common.core.validate.EditGroup;
import jakarta.validation.constraints.NotBlank;

/**
 * 20260324-陈伟华-新增：更新部门请求 DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "更新部门请求")
@Data
public class UpdateDeptCommand {

    @Schema(description = "部门ID")
    @NotNull(message = "部门ID不能为空", groups = EditGroup.class)
    private Long deptId;

    @Schema(description = "部门名称")
    @NotBlank(message = "部门名称不能为空", groups = EditGroup.class)
    @Size(max = 30, message = "部门名称长度不能超过30")
    private String deptName;

    @Schema(description = "父部门ID")
    private Long parentId = 0L;

    @Schema(description = "部门类别")
    private String deptCategory;

    @Schema(description = "显示顺序")
    private Integer orderNum;

    @Schema(description = "负责人ID")
    private Long leader;

    @Schema(description = "负责人")
    private String leaderName;

    @Schema(description = "联系电话")
    @Size(max = 20, message = "联系电话长度不能超过20")
    private String phone;

    @Schema(description = "邮箱")
    @Size(max = 50, message = "邮箱长度不能超过50")
    private String email;

    /** 更新人（由 Controller 设置） */
    private String updateBy;
}
