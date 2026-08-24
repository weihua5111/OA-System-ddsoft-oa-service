package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * IM群组快速应用创建/更新DTO
 */
public record GroupQuickAppCommand(
    @NotBlank(message = "群组ID不能为空")
    String groupId,

    @NotBlank(message = "应用名称不能为空")
    String appName,

    String appIcon,

    String appUrl,

    @NotBlank(message = "应用类型不能为空")
    String appType,

    String appConfig,

    Integer displayOrder
) {
    public GroupQuickAppCommand {
        if (displayOrder == null) displayOrder = 0;
    }
}
