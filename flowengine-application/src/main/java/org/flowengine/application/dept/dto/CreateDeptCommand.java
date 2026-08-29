package org.flowengine.application.dept.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.flowengine.common.core.validate.AddGroup;

/**
 * 20260324-陈伟华-新增：创建部门请求 DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "创建部门请求")
@Data
public class CreateDeptCommand {

    @Schema(description = "部门名称")
    @NotBlank(message = "部门名称不能为空", groups = AddGroup.class)
    @Size(max = 30, message = "部门名称长度不能超过30")
    private String deptName;

    @Schema(description = "父部门ID")
    private Long parentId = 0L;

    @Schema(description = "部门类别（1=公司, 2=部门, 3=项目组, 4=小组）")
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

    @Schema(description = "租户ID")
    private String tenantId;

    /** 创建人（由 Controller 设置） */
    private String createBy;
}
