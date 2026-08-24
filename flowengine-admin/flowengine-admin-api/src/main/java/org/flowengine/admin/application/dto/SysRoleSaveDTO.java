package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 角色保存/更新DTO
 */
@Data
@Schema(description = "角色保存/更新DTO")
public class SysRoleSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long roleId;

    @NotBlank(message = "角色名称不能为空")
    @Size(min = 2, max = 30, message = "角色名称长度必须在2-30之间")
    private String roleName;

    @NotBlank(message = "角色权限字符串不能为空")
    @Size(min = 2, max = 100, message = "角色权限字符串长度必须在2-100之间")
    private String roleKey;

    private Integer roleSort;
    private String dataScope;
    private String menuCheckStrictly;
    private String deptCheckStrictly;
    private String status;
    private Long officeId;
    private String roleEnname;
    private String roleType;
    private String sysData;
    private String useable;
    private List<Long> menuIds;
    private List<Long> deptIds;
    private String remark;
}