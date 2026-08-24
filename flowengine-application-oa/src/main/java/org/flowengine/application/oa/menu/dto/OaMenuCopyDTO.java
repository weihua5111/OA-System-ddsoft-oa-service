package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 菜单复制DTO
 *
 * @author ChenWeihua
 */
public record OaMenuCopyDTO(
        @NotBlank(message = "源类型ID不能为空")
        Long sourceTypeId,
        @NotBlank(message = "新类型名称不能为空")
        String newTypeName,
        @NotBlank(message = "新类型编码不能为空")
        String newTypeCode
) {
}
