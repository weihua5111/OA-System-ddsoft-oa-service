package org.flowengine.application.system.extend.dto;

import java.time.LocalDateTime;

/**
 * 角色扩展详情DTO
 *
 * @author ChenWeihua
 */
public record SysRoleExtendDetailDTO(
        Long extendId,
        Long roleId,
        String roleType,
        Long officeId,
        String officeName,
        Boolean sysData,
        String oldName,
        String oldEnname,
        String createBy,
        LocalDateTime createTime,
        String updateBy,
        LocalDateTime updateTime
) {
}
