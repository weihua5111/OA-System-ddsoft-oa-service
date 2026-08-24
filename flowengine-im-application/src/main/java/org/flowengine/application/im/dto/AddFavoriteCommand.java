package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 添加收藏请求 DTO
 *
 * @author 陈伟华
 */
public record AddFavoriteCommand(
        @NotBlank(message = "消息ID不能为空")
        String msgId
) {}
