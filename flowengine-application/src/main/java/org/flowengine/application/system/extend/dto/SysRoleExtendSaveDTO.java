package org.flowengine.application.system.extend.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 角色扩展保存DTO
 *
 * @author ChenWeihua
 */
public record SysRoleExtendSaveDTO(
        @NotNull(message = "角色ID不能为空")
        Long roleId,

        String roleType,
        Long officeId,
        String officeName,
        Boolean sysData,
        String oldName,
        String oldEnname
) {
}
