package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 挂起状态响应DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "挂起状态响应")
public record SuspendStatusResponse(
        @Schema(description = "是否已挂起")
        boolean isSuspended,

        @Schema(description = "挂起用户ID")
        Long suspendUserId,

        @Schema(description = "挂起用户名称")
        String suspendUserName,

        @Schema(description = "挂起时间")
        LocalDateTime suspendTime,

        @Schema(description = "挂起原因")
        String suspendReason,

        @Schema(description = "是否可以恢复")
        boolean canActivate
) {

    public static SuspendStatusResponse notSuspended() {
        return new SuspendStatusResponse(false, null, null, null, null, false);
    }
}
