package org.flowengine.application.role.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Set;

/**
 * 新增：更新角色请求 DTO
 *
 */
@Data
public class UpdateRoleCommand {

    private Long roleId;

    @Size(max = 30, message = "角色名称长度不能超过30")
    private String roleName;

    @Size(max = 100, message = "角色标识长度不能超过100")
    private String roleKey;

    private Integer roleSort;

    private Set<Long> menuIds;

    private Set<Long> deptIds;

    private String updateBy;
}
