package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 挂起操作响应DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "挂起操作响应")
public record SuspendResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "消息")
        String message,

        @Schema(description = "挂起时间")
        LocalDateTime suspendTime
) {

    public static SuspendResponse success(LocalDateTime suspendTime) {
        return new SuspendResponse(true, "挂起成功", suspendTime);
    }

    public static SuspendResponse failure(String message) {
        return new SuspendResponse(false, message, null);
    }
}
