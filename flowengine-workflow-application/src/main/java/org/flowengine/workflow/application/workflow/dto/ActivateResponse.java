package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 恢复操作响应DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "恢复操作响应")
public record ActivateResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "消息")
        String message,

        @Schema(description = "恢复时间")
        LocalDateTime activateTime
) {

    public static ActivateResponse successResult() {
        return new ActivateResponse(true, "恢复成功", LocalDateTime.now());
    }

    public static ActivateResponse failure(String message) {
        return new ActivateResponse(false, message, null);
    }
}
