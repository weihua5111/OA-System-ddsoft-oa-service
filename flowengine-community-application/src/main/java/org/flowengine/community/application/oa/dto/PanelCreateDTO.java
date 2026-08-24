package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 面板创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record PanelCreateDTO(
    @NotBlank(message = "面板类型不能为空")
    String panelType,
    @NotBlank(message = "面板名称不能为空")
    String panelName,
    String panelConfig,
    String isDefault
) {
}
