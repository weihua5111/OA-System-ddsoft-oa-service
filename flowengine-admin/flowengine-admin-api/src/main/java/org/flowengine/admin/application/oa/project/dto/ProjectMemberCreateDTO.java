package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;

/**
 * 项目成员创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectMemberCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    @NotBlank(message = "项目ID不能为空")
    private String projectId;

    /** 用户ID */
    private String userId;

    /** 用户名称 */
    @NotBlank(message = "用户名称不能为空")
    private String userName;

    /** 用户头像 */
    private String userImage;

    /** 部门ID */
    private String deptId;

    /** 部门名称 */
    private String deptName;

    /** 角色 */
    private String role;

    /** 角色名称 */
    private String roleName;
}
