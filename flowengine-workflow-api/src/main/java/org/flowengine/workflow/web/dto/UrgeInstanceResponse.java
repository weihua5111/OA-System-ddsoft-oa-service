package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 催办流程响应DTO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "催办流程响应")
public record UrgeInstanceResponse(
        @Schema(description = "是否成功")
        boolean success,

        @Schema(description = "催办人数")
        int urgeCount,

        @Schema(description = "催办时间")
        LocalDateTime urgeTime,

        @Schema(description = "被通知的用户列表")
        List<NotifiedUser> notifiedUsers,

        @Schema(description = "错误消息")
        String message
) {
    @Schema(description = "被通知的用户")
    public record NotifiedUser(
            @Schema(description = "用户ID")
            String userId,

            @Schema(description = "用户名称")
            String userName
    ) {}

    public static UrgeInstanceResponse success(int urgeCount, LocalDateTime urgeTime, List<NotifiedUser> notifiedUsers) {
        return new UrgeInstanceResponse(true, urgeCount, urgeTime, notifiedUsers, null);
    }

    public static UrgeInstanceResponse fail(String message) {
        return new UrgeInstanceResponse(false, 0, null, List.of(), message);
    }
}
