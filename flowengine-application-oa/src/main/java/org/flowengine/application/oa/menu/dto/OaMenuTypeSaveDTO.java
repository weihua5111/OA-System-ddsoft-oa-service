package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 菜单类型保存DTO
 *
 * @author ChenWeihua
 */
public record OaMenuTypeSaveDTO(
        Long typeId,
        @NotBlank(message = "类型名称不能为空")
        @Size(max = 100, message = "类型名称长度不能超过100")
        String typeName,
        @NotBlank(message = "类型编码不能为空")
        @Size(max = 50, message = "类型编码长度不能超过50")
        String typeCode,
        @Size(max = 100, message = "类型图标长度不能超过100")
        String icon,
        Boolean isDefault,
        Integer sort,
        String remark
) {
}
