package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 单用户催办响应DTO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "单用户催办响应")
public record UrgeSingleUserResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "是否已催办")
        boolean urged,

        @Schema(description = "催办时间")
        LocalDateTime urgeTime,

        @Schema(description = "错误消息")
        String message
) {
    public static UrgeSingleUserResponse success(LocalDateTime urgeTime) {
        return new UrgeSingleUserResponse(true, true, urgeTime, null);
    }

    public static UrgeSingleUserResponse skipped(String message) {
        return new UrgeSingleUserResponse(true, false, null, message);
    }

    public static UrgeSingleUserResponse fail(String message) {
        return new UrgeSingleUserResponse(false, false, null, message);
    }
}
