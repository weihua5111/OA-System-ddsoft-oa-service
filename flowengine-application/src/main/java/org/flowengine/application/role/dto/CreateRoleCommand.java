package org.flowengine.application.role.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Set;

/**
 * 20260324-陈伟华-新增：创建角色请求 DTO
 *
 * @author ChenWeihua
 */
@Data
public class CreateRoleCommand {

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 30, message = "角色名称长度不能超过30")
    private String roleName;

    @NotBlank(message = "角色标识不能为空")
    @Size(max = 100, message = "角色标识长度不能超过100")
    private String roleKey;

    private Integer roleSort = 0;

    private String tenantId;

    private Set<Long> menuIds;

    private String createBy;
}
