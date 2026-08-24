package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 菜单访问日志DTO
 *
 * @author ChenWeihua
 */
public record OaMenuAccessLogDTO(
        Long menuId,
        Long userId,
        String userName,
        Long menuTypeId,
        String menuTypeName,
        String menuName,
        String menuPath,
        String accessType,
        String ip,
        String userAgent,
        Boolean accessResult,
        String failReason
) {
}