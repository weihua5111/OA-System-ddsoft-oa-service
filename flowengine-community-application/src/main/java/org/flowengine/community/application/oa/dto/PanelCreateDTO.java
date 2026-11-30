package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 面板创建DTO
 *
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
