package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 群组应用绑定更新命令
 */
public record GroupAppCommand(
    @NotBlank(message = "群组ID不能为空")
    String groupId,

    String appListJson,

    String apps,

    String start
) {}
